package com.pulsesocial.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.pulsesocial.exception.ApiException;
import com.pulsesocial.model.MediaType;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class MediaStorageService {

    private static final Map<String, String> PHOTO_MIME_EXTENSIONS = Map.of(
        "image/jpeg", ".jpg",
        "image/jpg", ".jpg",
        "image/png", ".png",
        "image/gif", ".gif",
        "image/webp", ".webp"
    );

    private static final Map<String, String> VIDEO_MIME_EXTENSIONS = Map.of(
        "video/mp4", ".mp4",
        "video/webm", ".webm",
        "video/quicktime", ".mov",
        "video/x-m4v", ".m4v",
        "video/ogg", ".ogv"
    );

    private final Path uploadRoot;
    private final Cloudinary cloudinary;

    public MediaStorageService(
        @Value("${app.storage.upload-dir}") String uploadDir,
        @Value("${app.storage.provider:local}") String storageProvider,
        @Value("${CLOUDINARY_URL:}") String cloudinaryUrl
    ) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
        String provider = storageProvider.trim().toLowerCase(Locale.ROOT);
        if ("local".equals(provider)) {
            this.cloudinary = null;
        } else if ("cloudinary".equals(provider)) {
            if (cloudinaryUrl.isBlank()) {
                throw new IllegalStateException("CLOUDINARY_URL is required when MEDIA_STORAGE_PROVIDER=cloudinary");
            }
            this.cloudinary = new Cloudinary(cloudinaryUrl);
        } else {
            throw new IllegalStateException("Unsupported media storage provider: " + storageProvider);
        }
    }

    @PostConstruct
    public void init() {
        if (cloudinary != null) {
            return;
        }
        try {
            Files.createDirectories(uploadRoot);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not initialize upload directory: " + uploadRoot, ex);
        }
    }

    public StoredMedia storeMedia(MultipartFile file, boolean photosOnly) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Media file is required");
        }

        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";
        MediaType mediaType;
        String extension;

        if (PHOTO_MIME_EXTENSIONS.containsKey(contentType)) {
            mediaType = MediaType.PHOTO;
            extension = PHOTO_MIME_EXTENSIONS.get(contentType);
        } else if (!photosOnly && VIDEO_MIME_EXTENSIONS.containsKey(contentType)) {
            mediaType = MediaType.VIDEO;
            extension = VIDEO_MIME_EXTENSIONS.get(contentType);
        } else {
            String allowed = photosOnly
                ? "JPG, PNG, GIF, or WEBP image"
                : "photo (JPG, PNG, GIF, WEBP) or video (MP4, WEBM, MOV)";
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported media type. Please upload a " + allowed);
        }

        if (cloudinary != null) {
            String resourceType = mediaType == MediaType.VIDEO ? "video" : "image";
            String publicId = "pulsesocial/" + (photosOnly ? "avatars/" : "posts/") + UUID.randomUUID();
            try (InputStream in = file.getInputStream()) {
                Map<?, ?> result = cloudinary.uploader().upload(in, ObjectUtils.asMap(
                    "resource_type", resourceType,
                    "public_id", publicId,
                    "overwrite", false,
                    "unique_filename", false
                ));
                Object secureUrl = result.get("secure_url");
                Object storedPublicId = result.get("public_id");
                if (!(secureUrl instanceof String mediaUrl) || !mediaUrl.startsWith("https://")
                    || !(storedPublicId instanceof String returnedPublicId) || returnedPublicId.isBlank()) {
                    throw new ApiException(HttpStatus.BAD_GATEWAY, "Cloudinary returned an invalid media response");
                }
                return new StoredMedia(mediaUrl, returnedPublicId, mediaType, contentType, file.getSize());
            } catch (IOException ex) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "Failed to upload media to Cloudinary");
            }
        }

        String filename = UUID.randomUUID() + extension;
        Path target = uploadRoot.resolve(filename).normalize();
        if (!target.startsWith(uploadRoot)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid file path");
        }

        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store media file");
        }

        return new StoredMedia("/api/media/" + filename, null, mediaType, contentType, file.getSize());
    }

    public Resource loadAsResource(String filename) {
        if (filename == null || filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid media filename");
        }
        Path file = uploadRoot.resolve(filename).normalize();
        if (!file.startsWith(uploadRoot) || !Files.exists(file)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Media file not found");
        }
        try {
            Resource resource = new UrlResource(file.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Media file not readable");
            }
            return resource;
        } catch (MalformedURLException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Media file not found");
        }
    }

    public String probeContentType(Path filePath) {
        try {
            String detected = Files.probeContentType(filePath);
            return detected != null ? detected : "application/octet-stream";
        } catch (IOException ex) {
            return "application/octet-stream";
        }
    }

    public void deleteMedia(String mediaUrl, String publicId, MediaType mediaType) {
        if (publicId != null && !publicId.isBlank()) {
            if (cloudinary == null) {
                throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Cloudinary media cannot be deleted without Cloudinary configuration");
            }
            String resourceType = mediaType == MediaType.VIDEO ? "video" : "image";
            try {
                Map<?, ?> result = cloudinary.uploader().destroy(publicId, ObjectUtils.asMap(
                    "resource_type", resourceType,
                    "invalidate", true
                ));
                Object status = result.get("result");
                if (!"ok".equals(status) && !"not found".equals(status)) {
                    throw new ApiException(HttpStatus.BAD_GATEWAY, "Cloudinary could not delete the media");
                }
            } catch (IOException ex) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "Failed to delete media from Cloudinary");
            }
            return;
        }
        if (mediaUrl == null || !mediaUrl.startsWith("/api/media/")) {
            return;
        }
        String filename = mediaUrl.substring("/api/media/".length());
        if (filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            return;
        }
        try {
            Files.deleteIfExists(uploadRoot.resolve(filename).normalize());
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to delete media file");
        }
    }

    public record StoredMedia(
        String mediaUrl,
        String publicId,
        MediaType mediaType,
        String mimeType,
        long fileSize
    ) {}
}

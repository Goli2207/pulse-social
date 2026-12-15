package com.pulsesocial.service;

import com.pulsesocial.model.MediaType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MediaStorageServiceTest {

    @TempDir
    Path uploadDirectory;

    @Test
    void storesAndDeletesMediaLocallyWhenCloudinaryIsDisabled() throws IOException {
        MediaStorageService storage = new MediaStorageService(uploadDirectory.toString(), "local", "");
        storage.init();
        MockMultipartFile upload = new MockMultipartFile(
            "file",
            "photo.png",
            "image/png",
            new byte[] {1, 2, 3}
        );

        MediaStorageService.StoredMedia stored = storage.storeMedia(upload, false);
        String filename = stored.mediaUrl().substring("/api/media/".length());

        assertThat(stored.mediaUrl()).startsWith("/api/media/");
        assertThat(stored.publicId()).isNull();
        assertThat(stored.mediaType()).isEqualTo(MediaType.PHOTO);
        assertThat(Files.exists(uploadDirectory.resolve(filename))).isTrue();

        storage.deleteMedia(stored.mediaUrl(), stored.publicId(), stored.mediaType());

        assertThat(Files.exists(uploadDirectory.resolve(filename))).isFalse();
    }

    @Test
    void requiresCloudinaryCredentialsWhenCloudinaryStorageIsEnabled() {
        assertThatThrownBy(() -> new MediaStorageService(uploadDirectory.toString(), "cloudinary", ""))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("CLOUDINARY_URL is required");
    }
}

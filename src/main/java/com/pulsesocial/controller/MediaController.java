package com.pulsesocial.controller;

import com.pulsesocial.service.MediaStorageService;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourceRegion;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/media")
public class MediaController {

    private static final long CHUNK_SIZE = 1024 * 1024; // 1 MB chunks for smooth video seeking

    private final MediaStorageService mediaStorageService;

    public MediaController(MediaStorageService mediaStorageService) {
        this.mediaStorageService = mediaStorageService;
    }

    @GetMapping("/{filename:.+}")
    public ResponseEntity<ResourceRegion> streamMedia(
        @PathVariable String filename,
        @RequestHeader HttpHeaders headers
    ) throws IOException {
        Resource resource = mediaStorageService.loadAsResource(filename);
        Path path = resource.getFile().toPath();
        String mimeType = mediaStorageService.probeContentType(path);
        long contentLength = resource.contentLength();

        ResourceRegion region = resourceRegion(resource, headers, contentLength);
        HttpStatus status = headers.getRange().isEmpty() ? HttpStatus.OK : HttpStatus.PARTIAL_CONTENT;

        return ResponseEntity.status(status)
            .contentType(MediaTypeFactory.getMediaType(resource).orElse(MediaType.parseMediaType(mimeType)))
            .cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePublic())
            .body(region);
    }

    private ResourceRegion resourceRegion(Resource resource, HttpHeaders headers, long contentLength) {
        List<HttpRange> ranges = headers.getRange();
        if (ranges.isEmpty()) {
            long rangeLength = Math.min(CHUNK_SIZE, contentLength);
            return new ResourceRegion(resource, 0, rangeLength);
        }
        HttpRange range = ranges.get(0);
        long start = range.getRangeStart(contentLength);
        long end = range.getRangeEnd(contentLength);
        long rangeLength = Math.min(CHUNK_SIZE, end - start + 1);
        return new ResourceRegion(resource, start, rangeLength);
    }
}

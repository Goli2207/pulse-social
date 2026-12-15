package com.pulsesocial.controller;

import com.pulsesocial.dto.SocialDtos.PagedPostsResponse;
import com.pulsesocial.dto.SocialDtos.PostResponse;
import com.pulsesocial.model.User;
import com.pulsesocial.security.CurrentUserAccessor;
import com.pulsesocial.service.PostService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/posts")
public class PostController {

    private final PostService postService;
    private final CurrentUserAccessor currentUserAccessor;

    public PostController(PostService postService, CurrentUserAccessor currentUserAccessor) {
        this.postService = postService;
        this.currentUserAccessor = currentUserAccessor;
    }

    @GetMapping
    public ResponseEntity<PagedPostsResponse> getFeed(
        @RequestParam(defaultValue = "all") String filter,
        @RequestParam(required = false) Long authorId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size
    ) {
        Long viewerId = currentUserAccessor.getOptionalCurrentUser().map(User::getId).orElse(null);
        return ResponseEntity.ok(postService.getFeed(filter, authorId, page, size, viewerId));
    }

    @GetMapping("/{postId}")
    public ResponseEntity<PostResponse> getPost(@PathVariable Long postId) {
        Long viewerId = currentUserAccessor.getOptionalCurrentUser().map(User::getId).orElse(null);
        return ResponseEntity.ok(postService.getPost(postId, viewerId));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PostResponse> createPost(
        @RequestPart("file") MultipartFile file,
        @RequestParam(value = "caption", required = false, defaultValue = "") String caption
    ) {
        User author = currentUserAccessor.requireCurrentUser();
        return ResponseEntity.status(HttpStatus.CREATED).body(postService.createPost(author, file, caption));
    }

    @DeleteMapping("/{postId}")
    public ResponseEntity<Map<String, String>> deletePost(@PathVariable Long postId) {
        User currentUser = currentUserAccessor.requireCurrentUser();
        postService.deletePost(postId, currentUser);
        return ResponseEntity.ok(Map.of("message", "Post deleted"));
    }
}

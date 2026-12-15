package com.pulsesocial.controller;

import com.pulsesocial.dto.SocialDtos.CommentRequest;
import com.pulsesocial.dto.SocialDtos.CommentResponse;
import com.pulsesocial.model.User;
import com.pulsesocial.security.CurrentUserAccessor;
import com.pulsesocial.service.PostService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CommentController {

    private final PostService postService;
    private final CurrentUserAccessor currentUserAccessor;

    public CommentController(PostService postService, CurrentUserAccessor currentUserAccessor) {
        this.postService = postService;
        this.currentUserAccessor = currentUserAccessor;
    }

    @GetMapping("/posts/{postId}/comments")
    public ResponseEntity<List<CommentResponse>> getComments(@PathVariable Long postId) {
        Long viewerId = currentUserAccessor.getOptionalCurrentUser().map(User::getId).orElse(null);
        return ResponseEntity.ok(postService.getComments(postId, viewerId));
    }

    @PostMapping("/posts/{postId}/comments")
    public ResponseEntity<CommentResponse> addComment(
        @PathVariable Long postId,
        @Valid @RequestBody CommentRequest request
    ) {
        User author = currentUserAccessor.requireCurrentUser();
        return ResponseEntity.status(HttpStatus.CREATED).body(postService.addComment(postId, author, request));
    }

    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<Map<String, String>> deleteComment(@PathVariable Long commentId) {
        User currentUser = currentUserAccessor.requireCurrentUser();
        postService.deleteComment(commentId, currentUser);
        return ResponseEntity.ok(Map.of("message", "Comment deleted"));
    }
}

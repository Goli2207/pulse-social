package com.pulsesocial.controller;

import com.pulsesocial.dto.SocialDtos.ReactionRequest;
import com.pulsesocial.dto.SocialDtos.ReactionSummaryResponse;
import com.pulsesocial.model.User;
import com.pulsesocial.security.CurrentUserAccessor;
import com.pulsesocial.service.PostService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/posts/{postId}/reactions")
public class ReactionController {

    private final PostService postService;
    private final CurrentUserAccessor currentUserAccessor;

    public ReactionController(PostService postService, CurrentUserAccessor currentUserAccessor) {
        this.postService = postService;
        this.currentUserAccessor = currentUserAccessor;
    }

    @PostMapping
    public ResponseEntity<ReactionSummaryResponse> toggleReaction(
        @PathVariable Long postId,
        @Valid @RequestBody ReactionRequest request
    ) {
        User currentUser = currentUserAccessor.requireCurrentUser();
        return ResponseEntity.ok(postService.toggleReaction(postId, currentUser, request.type()));
    }
}

package com.pulsesocial.dto;

import com.pulsesocial.model.MediaType;
import com.pulsesocial.model.ReactionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public class SocialDtos {

    public record PostResponse(
        Long id,
        String caption,
        String mediaUrl,
        MediaType mediaType,
        String mimeType,
        long fileSize,
        Instant createdAt,
        UserSummary author,
        Map<ReactionType, Long> reactionCounts,
        long totalReactions,
        ReactionType currentUserReaction,
        long commentCount
    ) {}

    public record PagedPostsResponse(
        List<PostResponse> posts,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext
    ) {}

    public record ReactionRequest(
        @NotNull(message = "Reaction type is required")
        ReactionType type
    ) {}

    public record ReactionSummaryResponse(
        Long postId,
        Map<ReactionType, Long> reactionCounts,
        long totalReactions,
        ReactionType currentUserReaction
    ) {}

    public record CommentRequest(
        @NotBlank(message = "Comment cannot be empty")
        @Size(max = 1000, message = "Comment cannot exceed 1000 characters")
        String content
    ) {}

    public record CommentResponse(
        Long id,
        Long postId,
        String content,
        Instant createdAt,
        UserSummary author
    ) {}

    public record FollowToggleResponse(
        Long targetUserId,
        boolean following,
        long followersCount
    ) {}

    public record UpdateProfileRequest(
        @Size(min = 1, max = 80, message = "Display name must be between 1 and 80 characters")
        String displayName,
        @Size(max = 300, message = "Bio cannot exceed 300 characters")
        String bio
    ) {}
}

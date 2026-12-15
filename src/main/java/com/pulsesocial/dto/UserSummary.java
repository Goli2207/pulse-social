package com.pulsesocial.dto;

import java.time.Instant;

public record UserSummary(
    Long id,
    String username,
    String displayName,
    String bio,
    String avatarUrl,
    boolean following,
    long followersCount,
    long followingCount,
    long postsCount,
    Instant createdAt
) {}

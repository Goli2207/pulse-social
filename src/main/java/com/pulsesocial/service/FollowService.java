package com.pulsesocial.service;

import com.pulsesocial.dto.SocialDtos.FollowToggleResponse;
import com.pulsesocial.dto.UserSummary;
import com.pulsesocial.exception.ApiException;
import com.pulsesocial.model.Follow;
import com.pulsesocial.model.User;
import com.pulsesocial.repository.FollowRepository;
import com.pulsesocial.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class FollowService {

    private final FollowRepository followRepository;
    private final UserRepository userRepository;
    private final UserService userService;

    public FollowService(
        FollowRepository followRepository,
        UserRepository userRepository,
        UserService userService
    ) {
        this.followRepository = followRepository;
        this.userRepository = userRepository;
        this.userService = userService;
    }

    @Transactional
    public FollowToggleResponse toggleFollow(User currentUser, Long targetUserId) {
        if (currentUser.getId().equals(targetUserId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot follow yourself");
        }

        User target = userRepository.findById(targetUserId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Target user not found"));

        Optional<Follow> existing = followRepository.findByFollowerIdAndFollowingId(currentUser.getId(), targetUserId);
        boolean nowFollowing;
        if (existing.isPresent()) {
            followRepository.delete(existing.get());
            nowFollowing = false;
        } else {
            Follow follow = new Follow();
            follow.setFollower(currentUser);
            follow.setFollowing(target);
            followRepository.save(follow);
            nowFollowing = true;
        }

        long followersCount = followRepository.countByFollowingId(targetUserId);
        return new FollowToggleResponse(targetUserId, nowFollowing, followersCount);
    }

    @Transactional(readOnly = true)
    public List<UserSummary> getFollowers(Long userId, Long viewerId) {
        if (!userRepository.existsById(userId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "User not found");
        }
        return userService.toUserSummaries(followRepository.findFollowers(userId), viewerId);
    }

    @Transactional(readOnly = true)
    public List<UserSummary> getFollowing(Long userId, Long viewerId) {
        if (!userRepository.existsById(userId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "User not found");
        }
        return userService.toUserSummaries(followRepository.findFollowing(userId), viewerId);
    }
}

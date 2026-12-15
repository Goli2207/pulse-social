package com.pulsesocial.controller;

import com.pulsesocial.dto.SocialDtos.FollowToggleResponse;
import com.pulsesocial.dto.SocialDtos.UpdateProfileRequest;
import com.pulsesocial.dto.UserSummary;
import com.pulsesocial.model.User;
import com.pulsesocial.security.CurrentUserAccessor;
import com.pulsesocial.service.FollowService;
import com.pulsesocial.service.UserService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    private final FollowService followService;
    private final CurrentUserAccessor currentUserAccessor;

    public UserController(
        UserService userService,
        FollowService followService,
        CurrentUserAccessor currentUserAccessor
    ) {
        this.userService = userService;
        this.followService = followService;
        this.currentUserAccessor = currentUserAccessor;
    }

    @GetMapping("/search")
    public ResponseEntity<List<UserSummary>> searchUsers(@RequestParam(defaultValue = "") String q) {
        Long viewerId = currentUserAccessor.getOptionalCurrentUser().map(User::getId).orElse(null);
        return ResponseEntity.ok(userService.searchUsers(q, viewerId));
    }

    @GetMapping("/suggested")
    public ResponseEntity<List<UserSummary>> getSuggestedUsers() {
        Long viewerId = currentUserAccessor.getOptionalCurrentUser().map(User::getId).orElse(null);
        return ResponseEntity.ok(userService.getSuggestedUsers(viewerId));
    }

    @GetMapping("/{username}")
    public ResponseEntity<UserSummary> getProfile(@PathVariable String username) {
        Long viewerId = currentUserAccessor.getOptionalCurrentUser().map(User::getId).orElse(null);
        return ResponseEntity.ok(userService.getProfileByUsername(username, viewerId));
    }

    @PutMapping(value = "/me", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UserSummary> updateProfile(
        @RequestParam(value = "displayName", required = false) String displayName,
        @RequestParam(value = "bio", required = false) String bio,
        @RequestPart(value = "avatar", required = false) MultipartFile avatar
    ) {
        User currentUser = currentUserAccessor.requireCurrentUser();
        UpdateProfileRequest req = new UpdateProfileRequest(displayName, bio);
        return ResponseEntity.ok(userService.updateProfile(currentUser, req, avatar));
    }

    @PostMapping("/{userId}/follow")
    public ResponseEntity<FollowToggleResponse> toggleFollow(@PathVariable Long userId) {
        User currentUser = currentUserAccessor.requireCurrentUser();
        return ResponseEntity.ok(followService.toggleFollow(currentUser, userId));
    }

    @GetMapping("/{userId}/followers")
    public ResponseEntity<List<UserSummary>> getFollowers(@PathVariable Long userId) {
        Long viewerId = currentUserAccessor.getOptionalCurrentUser().map(User::getId).orElse(null);
        return ResponseEntity.ok(followService.getFollowers(userId, viewerId));
    }

    @GetMapping("/{userId}/following")
    public ResponseEntity<List<UserSummary>> getFollowing(@PathVariable Long userId) {
        Long viewerId = currentUserAccessor.getOptionalCurrentUser().map(User::getId).orElse(null);
        return ResponseEntity.ok(followService.getFollowing(userId, viewerId));
    }
}

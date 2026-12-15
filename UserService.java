package com.pulsesocial.service;

import com.pulsesocial.dto.AuthDtos.AuthResponse;
import com.pulsesocial.dto.AuthDtos.LoginRequest;
import com.pulsesocial.dto.AuthDtos.RegisterRequest;
import com.pulsesocial.dto.SocialDtos.UpdateProfileRequest;
import com.pulsesocial.dto.UserSummary;
import com.pulsesocial.exception.ApiException;
import com.pulsesocial.model.MediaType;
import com.pulsesocial.model.User;
import com.pulsesocial.repository.FollowRepository;
import com.pulsesocial.repository.PostRepository;
import com.pulsesocial.repository.UserRepository;
import com.pulsesocial.security.JwtService;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final FollowRepository followRepository;
    private final PostRepository postRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final MediaStorageService mediaStorageService;

    public UserService(
        UserRepository userRepository,
        FollowRepository followRepository,
        PostRepository postRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        MediaStorageService mediaStorageService
    ) {
        this.userRepository = userRepository;
        this.followRepository = followRepository;
        this.postRepository = postRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.mediaStorageService = mediaStorageService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String username = req.username().trim().toLowerCase();
        String email = req.email().trim().toLowerCase();

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new ApiException(HttpStatus.CONFLICT, "Username is already taken");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered");
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setDisplayName(req.displayName().trim());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setBio("");

        User saved = userRepository.save(user);
        String token = jwtService.generateToken(saved.getId(), saved.getUsername());
        return new AuthResponse(token, toUserSummary(saved, saved.getId()));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        String identifier = req.identifier().trim();
        User user = userRepository.findByUsernameIgnoreCase(identifier)
            .or(() -> userRepository.findByEmailIgnoreCase(identifier))
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid username/email or password"));

        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid username/email or password");
        }

        String token = jwtService.generateToken(user.getId(), user.getUsername());
        return new AuthResponse(token, toUserSummary(user, user.getId()));
    }

    @Transactional(readOnly = true)
    public UserSummary getProfileByUsername(String username, Long viewerId) {
        User user = userRepository.findByUsernameIgnoreCase(username)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User @" + username + " not found"));
        return toUserSummary(user, viewerId);
    }

    @Transactional(readOnly = true)
    public User getUserEntity(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
    }

    @Transactional
    public UserSummary updateProfile(User currentUser, UpdateProfileRequest req, MultipartFile avatarFile) {
        User user = getUserEntity(currentUser.getId());
        String previousAvatar = null;
        String previousAvatarPublicId = null;
        if (req != null) {
            if (req.displayName() != null && !req.displayName().isBlank()) {
                user.setDisplayName(req.displayName().trim());
            }
            if (req.bio() != null) {
                user.setBio(req.bio().trim());
            }
        }
        if (avatarFile != null && !avatarFile.isEmpty()) {
            previousAvatar = user.getAvatarUrl();
            previousAvatarPublicId = user.getAvatarPublicId();
            MediaStorageService.StoredMedia stored = mediaStorageService.storeMedia(avatarFile, true);
            user.setAvatarUrl(stored.mediaUrl());
            user.setAvatarPublicId(stored.publicId());
        }
        User saved = userRepository.save(user);
        if (previousAvatar != null) {
            mediaStorageService.deleteMedia(previousAvatar, previousAvatarPublicId, MediaType.PHOTO);
        }
        return toUserSummary(saved, saved.getId());
    }

    @Transactional(readOnly = true)
    public List<UserSummary> searchUsers(String query, Long viewerId) {
        String trimmed = query == null ? "" : query.trim();
        List<User> users = trimmed.isEmpty()
            ? userRepository.findSuggestedUsers(viewerId != null ? viewerId : -1L, PageRequest.of(0, 12))
            : userRepository.searchUsers(trimmed, PageRequest.of(0, 15));
        return toUserSummaries(users, viewerId);
    }

    @Transactional(readOnly = true)
    public List<UserSummary> getSuggestedUsers(Long viewerId) {
        List<User> users = userRepository.findSuggestedUsers(viewerId != null ? viewerId : -1L, PageRequest.of(0, 8));
        return toUserSummaries(users, viewerId);
    }

    public List<UserSummary> toUserSummaries(List<User> users, Long viewerId) {
        if (users.isEmpty()) {
            return List.of();
        }
        Set<Long> followedIds = new HashSet<>();
        if (viewerId != null) {
            List<Long> ids = users.stream().map(User::getId).toList();
            followedIds.addAll(followRepository.findFollowedTargetIds(viewerId, ids));
        }
        return users.stream()
            .map(u -> new UserSummary(
                u.getId(),
                u.getUsername(),
                u.getDisplayName(),
                u.getBio(),
                u.getAvatarUrl(),
                viewerId != null && followedIds.contains(u.getId()),
                followRepository.countByFollowingId(u.getId()),
                followRepository.countByFollowerId(u.getId()),
                postRepository.countByAuthorId(u.getId()),
                u.getCreatedAt()
            ))
            .toList();
    }

    public UserSummary toUserSummary(User user, Long viewerId) {
        boolean following = viewerId != null
            && !viewerId.equals(user.getId())
            && followRepository.existsByFollowerIdAndFollowingId(viewerId, user.getId());
        return new UserSummary(
            user.getId(),
            user.getUsername(),
            user.getDisplayName(),
            user.getBio(),
            user.getAvatarUrl(),
            following,
            followRepository.countByFollowingId(user.getId()),
            followRepository.countByFollowerId(user.getId()),
            postRepository.countByAuthorId(user.getId()),
            user.getCreatedAt()
        );
    }
}

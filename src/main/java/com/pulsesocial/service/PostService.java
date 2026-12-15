package com.pulsesocial.service;

import com.pulsesocial.dto.SocialDtos.*;
import com.pulsesocial.dto.UserSummary;
import com.pulsesocial.exception.ApiException;
import com.pulsesocial.model.*;
import com.pulsesocial.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

@Service
public class PostService {

    private final PostRepository postRepository;
    private final ReactionRepository reactionRepository;
    private final CommentRepository commentRepository;
    private final FollowRepository followRepository;
    private final UserService userService;
    private final MediaStorageService mediaStorageService;

    public PostService(
        PostRepository postRepository,
        ReactionRepository reactionRepository,
        CommentRepository commentRepository,
        FollowRepository followRepository,
        UserService userService,
        MediaStorageService mediaStorageService
    ) {
        this.postRepository = postRepository;
        this.reactionRepository = reactionRepository;
        this.commentRepository = commentRepository;
        this.followRepository = followRepository;
        this.userService = userService;
        this.mediaStorageService = mediaStorageService;
    }

    @Transactional
    public PostResponse createPost(User author, MultipartFile file, String caption) {
        MediaStorageService.StoredMedia stored = mediaStorageService.storeMedia(file, false);

        Post post = new Post();
        post.setAuthor(author);
        post.setCaption(caption != null ? caption.trim() : "");
        post.setMediaUrl(stored.mediaUrl());
        post.setMediaPublicId(stored.publicId());
        post.setMediaType(stored.mediaType());
        post.setMimeType(stored.mimeType());
        post.setFileSize(stored.fileSize());

        Post saved = postRepository.save(post);
        return toSinglePostResponse(saved, author.getId());
    }

    @Transactional(readOnly = true)
    public PagedPostsResponse getFeed(String filter, Long authorId, int page, int size, Long viewerId) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 30));
        Page<Post> postPage;

        if (authorId != null) {
            postPage = postRepository.findByAuthorIdWithAuthor(authorId, pageable);
        } else if ("following".equalsIgnoreCase(filter)) {
            if (viewerId == null) {
                return new PagedPostsResponse(List.of(), page, size, 0, 0, false);
            }
            postPage = postRepository.findFollowingFeed(viewerId, pageable);
        } else if ("photos".equalsIgnoreCase(filter)) {
            postPage = postRepository.findByMediaTypeWithAuthor(MediaType.PHOTO, pageable);
        } else if ("videos".equalsIgnoreCase(filter)) {
            postPage = postRepository.findByMediaTypeWithAuthor(MediaType.VIDEO, pageable);
        } else {
            postPage = postRepository.findAllWithAuthor(pageable);
        }

        List<PostResponse> items = enrichPosts(postPage.getContent(), viewerId);
        return new PagedPostsResponse(
            items,
            postPage.getNumber(),
            postPage.getSize(),
            postPage.getTotalElements(),
            postPage.getTotalPages(),
            postPage.hasNext()
        );
    }

    @Transactional(readOnly = true)
    public PostResponse getPost(Long postId, Long viewerId) {
        Post post = postRepository.findByIdWithAuthor(postId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Post not found"));
        return toSinglePostResponse(post, viewerId);
    }

    @Transactional
    public void deletePost(Long postId, User currentUser) {
        Post post = postRepository.findByIdWithAuthor(postId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Post not found"));
        if (!post.getAuthor().getId().equals(currentUser.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only delete your own posts");
        }
        String mediaUrl = post.getMediaUrl();
        String mediaPublicId = post.getMediaPublicId();
        MediaType mediaType = post.getMediaType();
        postRepository.delete(post);
        mediaStorageService.deleteMedia(mediaUrl, mediaPublicId, mediaType);
    }

    @Transactional
    public ReactionSummaryResponse toggleReaction(Long postId, User user, ReactionType requestedType) {
        Post post = postRepository.findById(postId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Post not found"));

        Optional<Reaction> existingOpt = reactionRepository.findByPostIdAndUserId(postId, user.getId());
        ReactionType activeReaction;

        if (existingOpt.isPresent()) {
            Reaction existing = existingOpt.get();
            if (existing.getReactionType() == requestedType) {
                reactionRepository.delete(existing);
                activeReaction = null;
            } else {
                existing.setReactionType(requestedType);
                reactionRepository.save(existing);
                activeReaction = requestedType;
            }
        } else {
            Reaction reaction = new Reaction();
            reaction.setPost(post);
            reaction.setUser(user);
            reaction.setReactionType(requestedType);
            reactionRepository.save(reaction);
            activeReaction = requestedType;
        }

        Map<ReactionType, Long> counts = emptyReactionMap();
        for (Object[] row : reactionRepository.countReactionsByPostId(postId)) {
            counts.put((ReactionType) row[0], ((Number) row[1]).longValue());
        }
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        return new ReactionSummaryResponse(postId, counts, total, activeReaction);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getComments(Long postId, Long viewerId) {
        if (!postRepository.existsById(postId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Post not found");
        }
        List<Comment> comments = commentRepository.findByPostIdWithAuthor(postId);
        return comments.stream()
            .map(c -> new CommentResponse(
                c.getId(),
                postId,
                c.getContent(),
                c.getCreatedAt(),
                userService.toUserSummary(c.getAuthor(), viewerId)
            ))
            .toList();
    }

    @Transactional
    public CommentResponse addComment(Long postId, User author, CommentRequest request) {
        Post post = postRepository.findById(postId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Post not found"));

        Comment comment = new Comment();
        comment.setPost(post);
        comment.setAuthor(author);
        comment.setContent(request.content().trim());

        Comment saved = commentRepository.save(comment);
        return new CommentResponse(
            saved.getId(),
            postId,
            saved.getContent(),
            saved.getCreatedAt(),
            userService.toUserSummary(author, author.getId())
        );
    }

    @Transactional
    public void deleteComment(Long commentId, User currentUser) {
        Comment comment = commentRepository.findByIdWithAuthor(commentId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Comment not found"));
        if (!comment.getAuthor().getId().equals(currentUser.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only delete your own comments");
        }
        commentRepository.delete(comment);
    }

    private PostResponse toSinglePostResponse(Post post, Long viewerId) {
        List<PostResponse> list = enrichPosts(List.of(post), viewerId);
        return list.get(0);
    }

    private List<PostResponse> enrichPosts(List<Post> posts, Long viewerId) {
        if (posts.isEmpty()) {
            return List.of();
        }

        List<Long> postIds = posts.stream().map(Post::getId).toList();
        Set<Long> authorIds = new HashSet<>();
        for (Post p : posts) {
            authorIds.add(p.getAuthor().getId());
        }

        Map<Long, Map<ReactionType, Long>> countsByPost = new HashMap<>();
        for (Long pid : postIds) {
            countsByPost.put(pid, emptyReactionMap());
        }
        for (Object[] row : reactionRepository.countReactionsByPostIds(postIds)) {
            Long pid = (Long) row[0];
            ReactionType type = (ReactionType) row[1];
            Long count = ((Number) row[2]).longValue();
            countsByPost.get(pid).put(type, count);
        }

        Map<Long, ReactionType> viewerReactions = new HashMap<>();
        Set<Long> followedAuthorIds = new HashSet<>();
        if (viewerId != null) {
            for (Object[] row : reactionRepository.findUserReactionsForPosts(viewerId, postIds)) {
                viewerReactions.put((Long) row[0], (ReactionType) row[1]);
            }
            followedAuthorIds.addAll(followRepository.findFollowedTargetIds(viewerId, authorIds));
        }

        Map<Long, Long> commentCounts = new HashMap<>();
        for (Object[] row : commentRepository.countByPostIds(postIds)) {
            commentCounts.put((Long) row[0], ((Number) row[1]).longValue());
        }

        return posts.stream().map(p -> {
            User author = p.getAuthor();
            UserSummary authorSummary = new UserSummary(
                author.getId(),
                author.getUsername(),
                author.getDisplayName(),
                author.getBio(),
                author.getAvatarUrl(),
                viewerId != null && followedAuthorIds.contains(author.getId()),
                followRepository.countByFollowingId(author.getId()),
                followRepository.countByFollowerId(author.getId()),
                postRepository.countByAuthorId(author.getId()),
                author.getCreatedAt()
            );

            Map<ReactionType, Long> rCounts = countsByPost.getOrDefault(p.getId(), emptyReactionMap());
            long totalReactions = rCounts.values().stream().mapToLong(Long::longValue).sum();
            long comments = commentCounts.getOrDefault(p.getId(), 0L);

            return new PostResponse(
                p.getId(),
                p.getCaption(),
                p.getMediaUrl(),
                p.getMediaType(),
                p.getMimeType(),
                p.getFileSize(),
                p.getCreatedAt(),
                authorSummary,
                rCounts,
                totalReactions,
                viewerReactions.get(p.getId()),
                comments
            );
        }).toList();
    }

    private Map<ReactionType, Long> emptyReactionMap() {
        Map<ReactionType, Long> map = new EnumMap<>(ReactionType.class);
        for (ReactionType type : ReactionType.values()) {
            map.put(type, 0L);
        }
        return map;
    }
}

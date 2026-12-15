package com.pulsesocial.repository;

import com.pulsesocial.model.Reaction;
import com.pulsesocial.model.ReactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReactionRepository extends JpaRepository<Reaction, Long> {

    Optional<Reaction> findByPostIdAndUserId(Long postId, Long userId);

    @Query("""
        SELECT r.post.id, r.reactionType, COUNT(r)
        FROM Reaction r
        WHERE r.post.id IN :postIds
        GROUP BY r.post.id, r.reactionType
        """)
    List<Object[]> countReactionsByPostIds(@Param("postIds") Collection<Long> postIds);

    @Query("""
        SELECT r.post.id, r.reactionType
        FROM Reaction r
        WHERE r.user.id = :userId AND r.post.id IN :postIds
        """)
    List<Object[]> findUserReactionsForPosts(@Param("userId") Long userId, @Param("postIds") Collection<Long> postIds);

    @Query("""
        SELECT r.reactionType, COUNT(r)
        FROM Reaction r
        WHERE r.post.id = :postId
        GROUP BY r.reactionType
        """)
    List<Object[]> countReactionsByPostId(@Param("postId") Long postId);

    void deleteByPostIdAndUserId(Long postId, Long userId);
}

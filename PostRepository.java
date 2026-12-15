package com.pulsesocial.repository;

import com.pulsesocial.model.MediaType;
import com.pulsesocial.model.Post;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Long> {

    @Query(
        value = "SELECT p FROM Post p JOIN FETCH p.author ORDER BY p.createdAt DESC",
        countQuery = "SELECT COUNT(p) FROM Post p"
    )
    Page<Post> findAllWithAuthor(Pageable pageable);

    @Query(
        value = "SELECT p FROM Post p JOIN FETCH p.author WHERE p.mediaType = :mediaType ORDER BY p.createdAt DESC",
        countQuery = "SELECT COUNT(p) FROM Post p WHERE p.mediaType = :mediaType"
    )
    Page<Post> findByMediaTypeWithAuthor(@Param("mediaType") MediaType mediaType, Pageable pageable);

    @Query(
        value = """
            SELECT p FROM Post p JOIN FETCH p.author
            WHERE p.author.id = :userId
               OR p.author.id IN (SELECT f.following.id FROM Follow f WHERE f.follower.id = :userId)
            ORDER BY p.createdAt DESC
            """,
        countQuery = """
            SELECT COUNT(p) FROM Post p
            WHERE p.author.id = :userId
               OR p.author.id IN (SELECT f.following.id FROM Follow f WHERE f.follower.id = :userId)
            """
    )
    Page<Post> findFollowingFeed(@Param("userId") Long userId, Pageable pageable);

    @Query(
        value = "SELECT p FROM Post p JOIN FETCH p.author WHERE p.author.id = :authorId ORDER BY p.createdAt DESC",
        countQuery = "SELECT COUNT(p) FROM Post p WHERE p.author.id = :authorId"
    )
    Page<Post> findByAuthorIdWithAuthor(@Param("authorId") Long authorId, Pageable pageable);

    @Query("SELECT p FROM Post p JOIN FETCH p.author WHERE p.id = :id")
    Optional<Post> findByIdWithAuthor(@Param("id") Long id);

    long countByAuthorId(Long authorId);
}

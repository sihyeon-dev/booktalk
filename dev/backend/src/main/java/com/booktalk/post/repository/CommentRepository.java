package com.booktalk.post.repository;

import com.booktalk.post.entity.Comment;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    /** 삭제한 댓글도 포함(목록에 "삭제된 댓글입니다"로 남음). 오래된 순. */
    @Query("""
            select c from Comment c join fetch c.writer
            where c.post.id = :postId
            order by c.createdAt, c.id
            """)
    List<Comment> findAllByPostId(@Param("postId") Long postId);

    /** 수정·삭제 대상: 댓글과 그 글이 모두 삭제되지 않은 것. */
    @Query("""
            select c from Comment c join fetch c.writer join fetch c.post p
            where c.id = :id and c.deletedAt is null and p.deletedAt is null
            """)
    Optional<Comment> findActive(@Param("id") Long id);

    /** 바뀐 행 수. 0이면 이미 삭제한 댓글이라 댓글 수를 다시 빼면 안 된다. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Comment c set c.deletedAt = :now where c.id = :id and c.deletedAt is null")
    int softDelete(@Param("id") Long id, @Param("now") LocalDateTime now);
}

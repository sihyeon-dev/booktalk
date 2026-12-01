package com.booktalk.admin.repository;

import com.booktalk.post.entity.Comment;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** 관리자용 댓글 조회·삭제 (api-spec.md 9장). 삭제된 댓글도 포함한다. AdminPostRepository와 같은 이유로 따로 둔다. */
public interface AdminCommentRepository extends Repository<Comment, Long> {

    String SEARCH_WHERE = "where (:keyword is null or c.content like :keyword or w.nickname like :keyword)";

    @Query(value = "select c from Comment c join fetch c.writer w join fetch c.post " + SEARCH_WHERE
            + " order by c.id desc",
            countQuery = "select count(c) from Comment c join c.writer w " + SEARCH_WHERE)
    Page<Comment> search(@Param("keyword") String keyword, Pageable pageable);

    @Query("select c from Comment c join fetch c.post where c.id = :id")
    Optional<Comment> findWithPost(@Param("id") Long id);

    @Query("select c from Comment c join fetch c.writer join fetch c.post where c.id in :ids")
    List<Comment> findAllWithWriter(@Param("ids") Collection<Long> ids);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Comment c set c.deletedAt = :now where c.id = :id and c.deletedAt is null")
    int softDelete(@Param("id") Long id, @Param("now") LocalDateTime now);
}

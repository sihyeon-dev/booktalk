package com.booktalk.admin.repository;

import com.booktalk.post.entity.Post;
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

/**
 * 관리자용 게시글 조회·삭제 (api-spec.md 9장). 삭제된 글도 보여야 해서 post 패키지 저장소와 따로 둔다.
 * post 패키지는 본인 글 기준으로 계속 바뀌므로, 관리자 쿼리는 여기서만 관리해 서로 영향을 주지 않게 한다.
 * 삭제 시각·댓글 수는 엔티티에서 updatable=false라 갱신 쿼리로만 바꾼다(Post 주석과 같은 이유).
 */
public interface AdminPostRepository extends Repository<Post, Long> {

    String SEARCH_WHERE = "where (:keyword is null or p.title like :keyword or w.nickname like :keyword)";

    @Query(value = "select p from Post p join fetch p.writer w " + SEARCH_WHERE + " order by p.id desc",
            countQuery = "select count(p) from Post p join p.writer w " + SEARCH_WHERE)
    Page<Post> search(@Param("keyword") String keyword, Pageable pageable);

    Optional<Post> findById(Long id);

    @Query("select p from Post p join fetch p.writer where p.id in :ids")
    List<Post> findAllWithWriter(@Param("ids") Collection<Long> ids);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Post p set p.deletedAt = :now where p.id = :id and p.deletedAt is null")
    int softDelete(@Param("id") Long id, @Param("now") LocalDateTime now);

    /** 지운 글이면 0을 돌려준다. 지운 글의 댓글 수는 더 쓰이지 않으므로 그대로 둬도 된다. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Post p set p.commentCount = p.commentCount - 1 where p.id = :id and p.deletedAt is null")
    int decreaseCommentCount(@Param("id") Long id);
}

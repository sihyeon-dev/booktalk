package com.booktalk.post.repository;

import com.booktalk.post.dto.PostListItem;
import com.booktalk.post.entity.Post;
import com.booktalk.post.entity.PostCategory;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostRepository extends JpaRepository<Post, Long> {

    String SEARCH_WHERE = """
            where p.deletedAt is null
              and (:category is null or p.category = :category)
              and (:pattern is null
                   or (:inTitle = true and p.title like :pattern escape '!')
                   or (:inContent = true and p.content like :pattern escape '!')
                   or (:inWriter = true and m.nickname like :pattern escape '!'))
            """;

    /**
     * 목록 (api-spec.md 7장). 본문(TEXT)을 읽지 않도록 목록에 쓰는 값만 뽑는다. 정렬은 pageable이 정한다.
     *
     * @param pattern LIKE 무늬('!'로 이스케이프). 검색하지 않으면 null
     */
    @Query(value = """
            select new com.booktalk.post.dto.PostListItem(
                p.id, p.category, p.title, m.id, m.nickname, p.commentCount, p.likeCount, p.viewCount, p.createdAt)
            from Post p join p.writer m
            """ + SEARCH_WHERE,
            countQuery = "select count(p) from Post p join p.writer m " + SEARCH_WHERE)
    Page<PostListItem> search(@Param("category") PostCategory category, @Param("pattern") String pattern,
                              @Param("inTitle") boolean inTitle, @Param("inContent") boolean inContent,
                              @Param("inWriter") boolean inWriter, Pageable pageable);

    /**
     * 이번 주 인기글 (api-spec.md 7장). since 이후에 쓴 글 중 추천이 1개 이상인 글. 정렬·개수는 pageable이 정한다.
     */
    @Query("""
            select new com.booktalk.post.dto.PostListItem(
                p.id, p.category, p.title, m.id, m.nickname, p.commentCount, p.likeCount, p.viewCount, p.createdAt)
            from Post p join p.writer m
            where p.deletedAt is null and p.createdAt >= :since and p.likeCount > 0
            """)
    List<PostListItem> findPopularSince(@Param("since") LocalDateTime since, Pageable pageable);

    /** 작품의 추천글 (api-spec.md 3장). 책추천 글만 work가 있다. 정렬은 pageable이 정한다. */
    @Query("""
            select new com.booktalk.post.dto.PostListItem(
                p.id, p.category, p.title, m.id, m.nickname, p.commentCount, p.likeCount, p.viewCount, p.createdAt)
            from Post p join p.writer m
            where p.work.id = :workId and p.deletedAt is null
            """)
    Slice<PostListItem> findByWork(@Param("workId") Long workId, Pageable pageable);

    /** 상세 응답에 쓰는 작성자·작품·판본을 함께 읽는다. */
    @Query("""
            select p from Post p
            join fetch p.writer
            left join fetch p.work
            left join fetch p.edition
            where p.id = :id and p.deletedAt is null
            """)
    Optional<Post> findDetail(@Param("id") Long id);

    Optional<Post> findByIdAndDeletedAtIsNull(Long id);

    boolean existsByIdAndDeletedAtIsNull(Long id);

    @Query("select p.likeCount from Post p where p.id = :id")
    int findLikeCount(@Param("id") Long id);

    // 아래 갱신 쿼리는 모두 바뀐 행 수를 돌려준다. 0이면 없거나 이미 삭제한 글이다.
    // 숫자는 DB에서 더하고 빼므로 동시에 눌러도 빠지지 않고, 갱신한 행은 트랜잭션이 끝날 때까지 잠긴다.

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Post p set p.viewCount = p.viewCount + 1 where p.id = :id and p.deletedAt is null")
    int increaseViewCount(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Post p set p.likeCount = p.likeCount + 1 where p.id = :id and p.deletedAt is null")
    int increaseLikeCount(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Post p set p.commentCount = p.commentCount + 1 where p.id = :id and p.deletedAt is null")
    int increaseCommentCount(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Post p set p.commentCount = p.commentCount - 1 where p.id = :id and p.deletedAt is null")
    int decreaseCommentCount(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Post p set p.deletedAt = :now where p.id = :id and p.deletedAt is null")
    int softDelete(@Param("id") Long id, @Param("now") LocalDateTime now);
}

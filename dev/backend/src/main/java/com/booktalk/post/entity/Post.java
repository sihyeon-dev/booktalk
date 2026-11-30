package com.booktalk.post.entity;

import com.booktalk.book.entity.Edition;
import com.booktalk.book.entity.Work;
import com.booktalk.common.entity.BaseTimeEntity;
import com.booktalk.member.entity.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * post 테이블 (db-design.md 4장).
 *
 * <p>조회·추천·댓글 수와 삭제 시각은 {@code updatable = false}다. 이 값들은 PostRepository의 갱신 쿼리로만 바꾼다.
 * 그러지 않으면 글을 수정할 때 JPA가 모든 칼럼을 다시 써서, 그 사이에 늘어난 숫자나 삭제 표시를 예전 값으로 덮는다.
 * 갱신 쿼리는 updated_at을 건드리지 않으므로 updatedAt은 글 내용을 고친 시각으로 남는다.
 */
@Getter
@Entity
@Table(name = "post")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member writer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PostCategory category;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    /** 책추천 글의 작품 (책 상세의 추천글 조회용). 일반 글은 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "work_id")
    private Work work;

    /** 책추천 글의 책 카드 판본. 일반 글은 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "edition_id")
    private Edition edition;

    @Column(nullable = false, updatable = false)
    private int viewCount;

    @Column(nullable = false, updatable = false)
    private int likeCount;

    @Column(nullable = false, updatable = false)
    private int commentCount;

    /** 소프트 삭제 시각 */
    @Column(updatable = false)
    private LocalDateTime deletedAt;

    private Post(Member writer, PostCategory category, String title, String content, Edition edition) {
        this.writer = writer;
        edit(category, title, content, edition);
    }

    /** edition은 책추천이면 연결할 판본(작품을 읽어 둔 것), 일반 글이면 null. */
    public static Post write(Member writer, PostCategory category, String title, String content, Edition edition) {
        return new Post(writer, category, title, content, edition);
    }

    /** 말머리와 책은 함께 바뀐다. 작품은 판본에서 가져와 둘이 어긋나지 않게 한다. */
    public void edit(PostCategory category, String title, String content, Edition edition) {
        this.category = category;
        this.title = title;
        this.content = content;
        this.edition = edition;
        this.work = edition == null ? null : edition.getWork();
    }

    /** memberId가 null(비회원)이면 false. */
    public boolean isWrittenBy(Long memberId) {
        return writer.getId().equals(memberId);
    }
}

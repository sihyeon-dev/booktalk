package com.booktalk.post.entity;

import com.booktalk.common.entity.BaseTimeEntity;
import com.booktalk.member.entity.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * comment 테이블 (db-design.md 4장). 대댓글은 없다.
 * deletedAt은 CommentRepository.softDelete로만 바꾼다(수정이 동시에 일어난 삭제를 되돌리지 않게, Post와 같은 이유).
 */
@Getter
@Entity
@Table(name = "comment")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Comment extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", nullable = false, updatable = false)
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member writer;

    @Column(nullable = false, length = 500)
    private String content;

    @Column(updatable = false)
    private LocalDateTime deletedAt;

    private Comment(Post post, Member writer, String content) {
        this.post = post;
        this.writer = writer;
        this.content = content;
    }

    public static Comment write(Post post, Member writer, String content) {
        return new Comment(post, writer, content);
    }

    public void edit(String content) {
        this.content = content;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    /** memberId가 null(비회원)이면 false. */
    public boolean isWrittenBy(Long memberId) {
        return writer.getId().equals(memberId);
    }
}

package com.booktalk.notice.entity;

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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * notice 테이블 (db-design.md 4장). 게시글과 별도 테이블이고, 관리자가 쓴다.
 * 작성·수정·삭제는 관리자 공지 관리(api-spec.md 9장, admin 패키지의 AdminNoticeService)가 한다.
 */
@Getter
@Entity
@Table(name = "notice")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notice extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "admin_id", nullable = false, updatable = false)
    private Member admin;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NoticeDisplay display;

    private Notice(Member admin, String title, String content, NoticeDisplay display) {
        this.admin = admin;
        this.title = title;
        this.content = content;
        this.display = display;
    }

    public static Notice write(Member admin, String title, String content, NoticeDisplay display) {
        return new Notice(admin, title, content, display);
    }

    /** 관리자 수정. 폼이 늘 세 칸을 모두 보내므로 셋 다 바꾼다. 작성 관리자는 처음 쓴 사람 그대로 둔다. */
    public void update(String title, String content, NoticeDisplay display) {
        this.title = title;
        this.content = content;
        this.display = display;
    }
}

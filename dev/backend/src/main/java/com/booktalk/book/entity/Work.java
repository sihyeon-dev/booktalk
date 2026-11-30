package com.booktalk.book.entity;

import com.booktalk.common.entity.BaseCreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * work 테이블 (db-design.md 4장). 같은 작품의 판본을 묶는 단위. 대화방·추천글은 작품에 붙는다.
 * title·author는 처음 저장된 판본의 값이고 이후 바꾸지 않는다.
 */
@Getter
@Entity
@Table(name = "work")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Work extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** db-design.md 2장 정규화 규칙 (WorkKeyNormalizer) */
    @Column(name = "work_key", nullable = false, length = 300)
    private String workKey;

    @Column(nullable = false)
    private String title;

    private String author;

    private Work(String workKey, String title, String author) {
        this.workKey = workKey;
        this.title = title;
        this.author = author;
    }

    public static Work create(String workKey, String title, String author) {
        return new Work(workKey, title, author);
    }
}

package com.booktalk.book.repository;

/** 책 메뉴 첫 화면 목록의 한 줄 (네이티브 쿼리 결과를 받는 인터페이스 프로젝션). */
public interface WorkRankRow {

    Long getWorkId();

    String getIsbn13();

    String getTitle();

    String getAuthor();

    String getThumbnailUrl();

    Long getCount();
}

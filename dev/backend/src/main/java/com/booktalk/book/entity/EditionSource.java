package com.booktalk.book.entity;

/** 판본을 어디서 얻었는지 (db-design.md 4장 edition.source, shelf-3d.md 5.2) */
public enum EditionSource {
    /** 카카오 책 검색으로 저장한 공용 판본(ISBN13 있음) */
    KAKAO,
    /** 회원이 표지 사진과 직접 쓴 제목으로 등록한 판본(ISBN13 없음, 그 회원만 씀) */
    PHOTO
}

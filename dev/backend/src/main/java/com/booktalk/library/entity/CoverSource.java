package com.booktalk.library.entity;

/** 서재 표지 출처 (db-design.md shelf_book.cover_source). UPLOAD는 표지 업로드(후순위)에서만 쓴다. */
public enum CoverSource {
    KAKAO, UPLOAD, NONE
}

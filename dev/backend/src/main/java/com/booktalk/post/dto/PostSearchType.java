package com.booktalk.post.dto;

/** 검색 대상 (api-spec.md 7장 searchType) */
public enum PostSearchType {
    TITLE_CONTENT,
    TITLE,
    WRITER;

    public boolean inTitle() {
        return this != WRITER;
    }

    public boolean inContent() {
        return this == TITLE_CONTENT;
    }

    public boolean inWriter() {
        return this == WRITER;
    }
}

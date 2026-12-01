package com.booktalk.notice.entity;

import java.util.List;

/** 공지 노출 위치 (db-design.md notice.display). BOTH는 홈과 커뮤니티 양쪽에 나온다. */
public enum NoticeDisplay {
    HOME,
    COMMUNITY,
    BOTH;

    /** 이 위치에서 보여 줄 공지의 display 값들. HOME → [HOME, BOTH] */
    public List<NoticeDisplay> shownHere() {
        return this == BOTH ? List.of(values()) : List.of(this, BOTH);
    }
}

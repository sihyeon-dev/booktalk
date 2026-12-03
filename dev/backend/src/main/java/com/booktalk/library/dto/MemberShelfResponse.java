package com.booktalk.library.dto;

import com.booktalk.library.entity.Bookshelf;

/**
 * 회원의 서재 위치 (api-spec.md 5.2 "회원의 서재 찾기"). 닉네임을 눌러 서재로 갈 때 memberId만 아는 화면이 쓴다.
 * 비공개여도 서재 번호와 공개 여부만 알려 주고(책·꾸미기는 서재 조회가 따로 막는다), 화면이 안내를 보여 준다.
 */
public record MemberShelfResponse(Long shelfId, boolean isPublic) {
    public static MemberShelfResponse from(Bookshelf shelf) {
        return new MemberShelfResponse(shelf.getId(), shelf.isPublicShelf());
    }
}

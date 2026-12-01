package com.booktalk.note.client;

import java.util.List;

/**
 * AI에 보내는 재료 (prd.md 4.6): 책 제목·저자·책소개(없으면 null)와 이 책의 내 독서 노트(최근 것부터, 없으면 빈 목록).
 * 회원을 알아볼 수 있는 값(닉네임, 이메일, id)은 넣지 않는다.
 */
public record RereadGuidePrompt(String title, String author, String description, List<NoteInput> notes) {

    /** 노트 한 개. page·quote는 없으면 null. */
    public record NoteInput(String page, String quote, String thought) {
    }
}

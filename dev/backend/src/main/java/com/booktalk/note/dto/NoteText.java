package com.booktalk.note.dto;

/** 노트 요청의 선택 칸(쪽수·구절) 다듬기. */
final class NoteText {

    private NoteText() {
    }

    /** 앞뒤 공백을 빼고, 남는 것이 없으면 null. 길이 검사는 다듬은 값으로 한다. */
    static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }
}

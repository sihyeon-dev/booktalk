package com.booktalk.common.response;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 이전 메시지 이어 불러오기 (api-spec.md 1.3): before(이 id보다 오래된 것) + size.
 * 새 메시지가 계속 붙어 페이지 번호가 밀리므로 id 커서를 쓴다.
 */
public record CursorResponse<T>(List<T> items, boolean hasNext) {

    /**
     * 레파지토리는 size + 1건을 최신순(id 내림차순)으로 읽어 넘긴다.
     * 한 건이 더 있으면 hasNext = true, 넘긴 목록은 오래된 순서로 뒤집어 돌려준다.
     */
    public static <T> CursorResponse<T> fromNewestFirst(List<T> newestFirst, int size) {
        boolean hasNext = newestFirst.size() > size;
        List<T> items = new ArrayList<>(hasNext ? newestFirst.subList(0, size) : newestFirst);
        Collections.reverse(items);
        return new CursorResponse<>(items, hasNext);
    }
}

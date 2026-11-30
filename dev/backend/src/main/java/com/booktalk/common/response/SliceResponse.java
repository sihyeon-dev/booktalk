package com.booktalk.common.response;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Slice;

/**
 * 무한 스크롤 목록 (api-spec.md 1.3): 대화방 목록, 책 검색, 서재 탐색.
 * 전체 개수를 세지 않아 count 쿼리가 없다.
 */
public record SliceResponse<T>(List<T> items, int page, int size, boolean hasNext) {

    public static <T> SliceResponse<T> from(Slice<T> slice) {
        return new SliceResponse<>(slice.getContent(), slice.getNumber(), slice.getSize(), slice.hasNext());
    }

    /** 엔티티 Slice를 응답 DTO로 바꿀 때. 서비스(트랜잭션 안)에서 부른다. */
    public static <E, T> SliceResponse<T> from(Slice<E> slice, Function<E, T> mapper) {
        return from(slice.map(mapper));
    }
}

package com.booktalk.chat.dto;

import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;

/**
 * 대화방 목록 조건 (api-spec.md 4.1). 정렬은 범위마다 고를 수 있는 값이 다르다.
 * 컨트롤러가 값 하나하나의 형식을 확인하고, 범위와 정렬이 맞는지는 여기서 확인한다.
 *
 * @param keyword 앞뒤 공백을 뺀 검색어. 없으면 null
 */
public record RoomListCondition(Scope scope, Sort sort, String keyword, int page, int size) {

    public enum Scope { EXPLORE, MINE }

    public enum Sort { POPULAR, LATEST, RECENT_MESSAGE, JOINED }

    public static RoomListCondition of(String scope, String sort, String keyword, int page, int size) {
        Scope s = Scope.valueOf(scope);
        Sort o = sort == null || sort.isBlank() ? defaultSort(s) : Sort.valueOf(sort);
        if (!allowed(s, o)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "대화방 탐색은 POPULAR·LATEST, 내 대화방은 RECENT_MESSAGE·JOINED로 정렬합니다.");
        }
        String k = keyword == null || keyword.isBlank() ? null : keyword.strip();
        return new RoomListCondition(s, o, k, page, size);
    }

    private static Sort defaultSort(Scope scope) {
        return scope == Scope.EXPLORE ? Sort.POPULAR : Sort.RECENT_MESSAGE;
    }

    private static boolean allowed(Scope scope, Sort sort) {
        return scope == Scope.EXPLORE
                ? sort == Sort.POPULAR || sort == Sort.LATEST
                : sort == Sort.RECENT_MESSAGE || sort == Sort.JOINED;
    }

    /** LIKE에 넣을 패턴. %·_·\ 는 글자 그대로 찾도록 이스케이프한다(MySQL 기본 이스케이프 문자는 \). */
    public String keywordPattern() {
        if (keyword == null) {
            return null;
        }
        String escaped = keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }
}

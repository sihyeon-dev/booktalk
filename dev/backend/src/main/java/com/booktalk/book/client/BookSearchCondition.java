package com.booktalk.book.client;

/**
 * 책 검색 조건. 캐시 키로도 쓰이므로(record의 equals) 값은 정리된 상태로 만든다.
 *
 * @param query  앞뒤 공백을 뺀 검색어
 * @param target title·isbn·publisher·person, 전체 검색이면 null
 * @param sort   accuracy·latest
 * @param page   외부 API 기준 1부터 (우리 API는 0부터 받아 서비스가 바꿈, api-spec.md 3장)
 * @param size   1~50
 */
public record BookSearchCondition(String query, String target, String sort, int page, int size) {
}

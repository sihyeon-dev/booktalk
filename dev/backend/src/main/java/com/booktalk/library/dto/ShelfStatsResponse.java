package com.booktalk.library.dto;

import java.util.List;

/**
 * 독서 통계 (api-spec.md 5.1 GET /api/shelves/me/stats, 5.2 GET /api/shelves/{shelfId}/stats).
 * 모든 수는 그 해(한국 시간) 완독 이력 기준이며, 같은 책을 두 번 완독하면 두 번 센다(prd.md 4.4).
 *
 * @param year          조회한 연도
 * @param years         고를 수 있는 연도(올해부터 가장 이른 완독 연도까지 내림차순, 이력이 없으면 올해만)
 * @param finishedCount 그 해 완독 이력 수
 * @param bookCount     그 해 완독한 서로 다른 책 수
 * @param rereadCount   그 해 완독 중 두 번째 이상 완독(재독) 수
 * @param months        1~12월 완독 수(항상 12개)
 * @param topAuthors    그 해 많이 완독한 저자 최대 3명(완독 수 많은 순, 같으면 이름순)
 */
public record ShelfStatsResponse(int year, List<Integer> years, long finishedCount, long bookCount,
                                 long rereadCount, List<Month> months, List<Author> topAuthors) {

    public record Month(int month, long count) {
    }

    public record Author(String name, long count) {
    }
}

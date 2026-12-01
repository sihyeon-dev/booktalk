package com.booktalk.book.dto;

import com.booktalk.book.repository.WorkRankRow;

/**
 * "책" 메뉴 첫 화면 카드 하나 (api-spec.md 3장). isbn13·thumbnailUrl은 대표 판본의 값이다.
 * count는 most-talked면 최근 24시간 일반 메시지 수, most-read면 완독한 회원 수.
 */
public record WorkRankItem(Long workId, String isbn13, String title, String author, String thumbnailUrl,
                           long count) {

    public static WorkRankItem from(WorkRankRow row) {
        return new WorkRankItem(row.getWorkId(), row.getIsbn13(), row.getTitle(), row.getAuthor(),
                row.getThumbnailUrl(), row.getCount());
    }
}

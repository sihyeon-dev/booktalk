package com.booktalk.library.dto;

import com.booktalk.book.support.ValidIsbn13;
import com.booktalk.library.entity.CoverSource;
import com.booktalk.library.entity.ReadStatus;
import jakarta.validation.constraints.Pattern;

/**
 * 책 담기 (api-spec.md 5.1). 책은 isbn13만 받는다(api-spec.md 1.5).
 * isbn13이 없으면 서비스에서 ISBN13_REQUIRED. coverSource·readStatus는 생략하면 KAKAO·BEFORE.
 */
public record ShelfBookAddRequest(
        @ValidIsbn13 String isbn13,
        @Pattern(regexp = "KAKAO|NONE", message = "표지는 KAKAO·NONE 중 하나입니다.") String coverSource,
        ReadStatus readStatus
) {

    public CoverSource coverSourceOrDefault() {
        return coverSource == null ? CoverSource.KAKAO : CoverSource.valueOf(coverSource);
    }

    public ReadStatus readStatusOrDefault() {
        return readStatus == null ? ReadStatus.BEFORE : readStatus;
    }
}

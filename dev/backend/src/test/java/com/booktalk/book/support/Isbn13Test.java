package com.booktalk.book.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class Isbn13Test {

    @ParameterizedTest
    @ValueSource(strings = {"9788932917245", "9791164455300", "9788966260959"})
    void 실제_ISBN13은_통과(String isbn) {
        assertThat(Isbn13.isValid(isbn)).isTrue();
    }

    /** 카카오 isbn 칸에 실제로 섞여 온 ISBN이 아닌 13자리 값과 형식 오류 */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "2090000162851",  // 서점 내부 코드
            "8809038382544",  // 상품 바코드
            "480D160813550",  // 전자책 코드(문자 포함)
            "9788932917246",  // 검사 숫자 틀림
            "8932917248",     // ISBN10
            "978893291724",   // 12자리
            "97889329172455"  // 14자리
    })
    void ISBN13이_아니면_실패(String value) {
        assertThat(Isbn13.isValid(value)).isFalse();
    }
}

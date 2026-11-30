package com.booktalk.book.client;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 카카오 응답 값 정리 (실제 응답에서 본 모양). HTTP 호출은 하지 않는다. */
class KakaoBookSearchClientTest {

    @Test
    void ISBN10과_ISBN13이_함께_오면_ISBN13만_고른다() {
        assertThat(KakaoBookSearchClient.pickIsbn13("8932917248 9788932917245")).isEqualTo("9788932917245");
        assertThat(KakaoBookSearchClient.pickIsbn13(" 9788934972723")).isEqualTo("9788934972723");
    }

    @Test
    void ISBN이_아닌_13자리만_오면_null() {
        assertThat(KakaoBookSearchClient.pickIsbn13(" 2090000162851")).isNull();
        assertThat(KakaoBookSearchClient.pickIsbn13(" 480D160813550")).isNull();
        assertThat(KakaoBookSearchClient.pickIsbn13("8932917248")).isNull();
        assertThat(KakaoBookSearchClient.pickIsbn13("")).isNull();
        assertThat(KakaoBookSearchClient.pickIsbn13(null)).isNull();
    }

    @Test
    void 판매가_마이너스1_빈_문자열_빈_저자는_null_또는_빈_목록() {
        var doc = new KakaoBookResponse.Document("데미안", List.of("헤르만 헤세", " "), List.of(),
                "", "2009-01-20T00:00:00.000+09:00", "8937460440 9788937460449", "", " ", 8000, -1);

        BookInfo info = KakaoBookSearchClient.toBookInfo(doc);

        assertThat(info.isbn13()).isEqualTo("9788937460449");
        assertThat(info.authors()).containsExactly("헤르만 헤세");
        assertThat(info.publisher()).isNull();
        assertThat(info.publishedDate()).isEqualTo(LocalDate.of(2009, 1, 20));
        assertThat(info.thumbnailUrl()).isNull();
        assertThat(info.description()).isNull();
        assertThat(info.price()).isEqualTo(8000);
        assertThat(info.salePrice()).isNull();
        assertThat(info.selectable()).isTrue();
    }

    @Test
    void 출판일이_비어_있으면_null() {
        var doc = new KakaoBookResponse.Document("책", null, null, null, "", null, null, null, null, null);

        BookInfo info = KakaoBookSearchClient.toBookInfo(doc);

        assertThat(info.publishedDate()).isNull();
        assertThat(info.authors()).isEmpty();
        assertThat(info.selectable()).isFalse();
    }
}

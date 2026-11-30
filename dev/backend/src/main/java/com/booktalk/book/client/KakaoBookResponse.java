package com.booktalk.book.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/** 카카오 책 검색 응답 원본 (prd.md 4.2). 이 타입은 client 패키지 밖으로 나가지 않는다. */
@JsonIgnoreProperties(ignoreUnknown = true)
record KakaoBookResponse(Meta meta, List<Document> documents) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Meta(@JsonProperty("is_end") boolean isEnd) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Document(
            String title,
            List<String> authors,
            List<String> translators,
            String publisher,
            String datetime,
            String isbn,
            String thumbnail,
            String contents,
            Integer price,
            @JsonProperty("sale_price") Integer salePrice
    ) {
    }
}

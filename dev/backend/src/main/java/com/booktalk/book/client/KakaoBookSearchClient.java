package com.booktalk.book.client;

import com.booktalk.book.support.Isbn13;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriBuilder;

/**
 * 카카오 책 검색 API 호출 (GET /v3/search/book, prd.md 4.2).
 * 같은 조건은 서버 메모리에 짧게 캐시한다(application.yml spring.cache, 10분). 실패(예외)는 캐시되지 않는다.
 * 키와 검색어는 로그에 남기지 않는다.
 */
@Slf4j
@Component
public class KakaoBookSearchClient implements BookSearchClient {

    private static final String SEARCH_PATH = "/v3/search/book";
    private static final int ISBN_LOOKUP_SIZE = 10;

    private final RestClient restClient;

    public KakaoBookSearchClient(KakaoProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());
        this.restClient = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "KakaoAK " + properties.restApiKey())
                .build();
    }

    @Override
    @Cacheable(cacheNames = "bookSearch", key = "#condition")
    public BookSearchPage search(BookSearchCondition condition) {
        KakaoBookResponse response = call(condition.query(), condition.target(), condition.sort(),
                condition.page(), condition.size());
        List<BookInfo> items = documents(response).stream().map(KakaoBookSearchClient::toBookInfo).toList();
        boolean last = response == null || response.meta() == null || response.meta().isEnd();
        return new BookSearchPage(items, last);
    }

    /**
     * target=isbn으로 조회하고, 결과 중 ISBN13이 정확히 같은 것만 고른다(첫 결과를 그대로 믿지 않음).
     * 없는 결과(빈 값)도 캐시해 같은 ISBN으로 카카오를 거듭 부르지 않게 한다.
     */
    @Override
    @Cacheable(cacheNames = "bookByIsbn", key = "#isbn13")
    public Optional<BookInfo> findByIsbn13(String isbn13) {
        KakaoBookResponse response = call(isbn13, "isbn", "accuracy", 1, ISBN_LOOKUP_SIZE);
        return documents(response).stream()
                .map(KakaoBookSearchClient::toBookInfo)
                .filter(info -> isbn13.equals(info.isbn13()))
                .findFirst();
    }

    private KakaoBookResponse call(String query, String target, String sort, int page, int size) {
        long start = System.currentTimeMillis();
        try {
            KakaoBookResponse response = restClient.get()
                    // 검색어는 URI 템플릿 변수로 넘겨 &·+ 같은 문자도 값으로 인코딩되게 한다.
                    .uri(builder -> buildUri(builder, query, target, sort, page, size))
                    .retrieve()
                    .body(KakaoBookResponse.class);
            log.info("카카오 책 검색 호출 target={} page={} size={} {}ms",
                    target, page, size, System.currentTimeMillis() - start);
            return response;
        } catch (RestClientResponseException e) {
            log.warn("카카오 책 검색 실패 status={} {}ms", e.getStatusCode().value(), System.currentTimeMillis() - start);
            throw new BusinessException(ErrorCode.BOOK_API_ERROR);
        } catch (RestClientException e) {
            log.warn("카카오 책 검색 실패 원인={} {}ms", e.getClass().getSimpleName(), System.currentTimeMillis() - start);
            throw new BusinessException(ErrorCode.BOOK_API_ERROR);
        }
    }

    private static URI buildUri(UriBuilder builder, String query, String target, String sort, int page, int size) {
        builder.path(SEARCH_PATH)
                .queryParam("query", "{query}")
                .queryParam("sort", sort)
                .queryParam("page", page)
                .queryParam("size", size);
        if (target != null) {
            builder.queryParam("target", target);
        }
        return builder.build(query);
    }

    private static List<KakaoBookResponse.Document> documents(KakaoBookResponse response) {
        return response == null || response.documents() == null ? List.of() : response.documents();
    }

    /** 카카오 값 정리: isbn은 "ISBN10 ISBN13"을 나눠 유효한 ISBN13만, -1 가격·빈 문자열은 null. */
    static BookInfo toBookInfo(KakaoBookResponse.Document d) {
        return new BookInfo(
                pickIsbn13(d.isbn()),
                d.title() == null ? "" : d.title().strip(),
                cleanList(d.authors()),
                cleanList(d.translators()),
                blankToNull(d.publisher()),
                parseDate(d.datetime()),
                blankToNull(d.thumbnail()),
                blankToNull(d.contents()),
                positiveOrNull(d.price()),
                positiveOrNull(d.salePrice()));
    }

    static String pickIsbn13(String isbn) {
        if (isbn == null || isbn.isBlank()) {
            return null;
        }
        return Arrays.stream(isbn.strip().split("\\s+"))
                .filter(Isbn13::isValid)
                .findFirst()
                .orElse(null);
    }

    private static List<String> cleanList(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream().map(KakaoBookSearchClient::blankToNull).filter(Objects::nonNull).toList();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static Integer positiveOrNull(Integer value) {
        return value == null || value < 0 ? null : value;
    }

    private static LocalDate parseDate(String datetime) {
        if (datetime == null || datetime.length() < 10) {
            return null;
        }
        try {
            return LocalDate.parse(datetime.substring(0, 10));
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}

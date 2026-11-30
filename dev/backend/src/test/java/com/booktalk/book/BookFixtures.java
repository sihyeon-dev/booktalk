package com.booktalk.book;

import com.booktalk.book.client.BookInfo;
import java.time.LocalDate;
import java.util.List;

/** 책 테스트용 값. DB에 저장하는 테스트는 실제 책과 겹치지 않도록 979-11-99999-로 시작하는 ISBN을 만든다. */
public final class BookFixtures {

    private BookFixtures() {
    }

    /** 앞 12자리에 검사 숫자를 붙여 유효한 ISBN13을 만든다. */
    public static String isbn13(String first12) {
        int sum = 0;
        for (int i = 0; i < 12; i++) {
            int digit = first12.charAt(i) - '0';
            sum += (i % 2 == 0) ? digit : digit * 3;
        }
        return first12 + (10 - sum % 10) % 10;
    }

    /** 테스트 전용 ISBN: 979119999 + 세 자리 번호 */
    public static String testIsbn(int number) {
        return isbn13("979119999" + String.format("%03d", number));
    }

    public static BookInfo book(String isbn13, String title, String author) {
        return new BookInfo(isbn13, title, List.of(author), List.of("번역가"), "테스트출판사",
                LocalDate.of(2020, 1, 2), "https://example.com/cover.jpg", "책 소개", 10000, 9000);
    }
}

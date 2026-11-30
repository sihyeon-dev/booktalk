package com.booktalk.book.client;

import java.util.List;

/** 검색 결과 한 페이지. last가 true면 더 불러올 것이 없다. */
public record BookSearchPage(List<BookInfo> items, boolean last) {

    public BookSearchPage {
        items = List.copyOf(items);
    }
}

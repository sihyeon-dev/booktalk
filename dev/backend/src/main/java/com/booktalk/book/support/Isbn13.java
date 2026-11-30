package com.booktalk.book.support;

/**
 * ISBN13 형식 검사: 13자리 숫자 + 978·979로 시작 + 마지막 자리(검사 숫자)가 맞음.
 * 카카오 isbn 칸에는 ISBN이 아닌 13자리(209로 시작하는 내부 코드, 880 상품 바코드, 480D… 전자책 코드)도
 * 섞여 와서, 자리 수만 보면 이런 값이 판본으로 저장된다(db-design.md 4장 edition).
 */
public final class Isbn13 {

    private Isbn13() {
    }

    public static boolean isValid(String value) {
        if (value == null || value.length() != 13) {
            return false;
        }
        for (int i = 0; i < 13; i++) {
            char c = value.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        if (!value.startsWith("978") && !value.startsWith("979")) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 12; i++) {
            int digit = value.charAt(i) - '0';
            sum += (i % 2 == 0) ? digit : digit * 3;
        }
        int check = (10 - sum % 10) % 10;
        return check == value.charAt(12) - '0';
    }
}

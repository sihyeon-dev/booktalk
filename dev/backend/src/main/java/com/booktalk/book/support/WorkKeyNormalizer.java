package com.booktalk.book.support;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 작품 구분값(work.work_key) 만들기 (db-design.md 2장). 같은 작품의 판본을 하나로 묶는 규칙은 이 한 곳에만 둔다
 * (개발_적용_가이드.md 2장 ⑥). 규칙을 바꾸면 이미 저장된 work_key와 어긋나므로 db-design.md를 먼저 고친다.
 *
 * <p>다른 작품이 하나로 잘못 묶이는 것이 같은 작품이 둘로 갈라지는 것보다 나쁘므로, 애매한 부분은 지우지 않는다.
 * 예: 콜론 뒤를 지우면 "사피엔스: 그래픽 히스토리 Vol.1"이 "사피엔스"와 묶이므로 콜론 뒤는 그대로 둔다.
 */
public final class WorkKeyNormalizer {

    public static final String SEPARATOR = "::";
    /** work_key는 VARCHAR(300): 제목 200 + "::" 2 + 저자 98 */
    static final int TITLE_MAX = 200;
    static final int AUTHOR_MAX = 98;

    /** 안쪽부터 닫힌 괄호 하나: (..) 또는 [..] */
    private static final Pattern CLOSED_BRACKET = Pattern.compile("\\([^()\\[\\]]*\\)|\\[[^()\\[\\]]*]");
    /** 카카오가 긴 제목을 "…(시리즈 2..."처럼 잘라 보낸 닫히지 않은 괄호: 여는 괄호부터 끝까지 */
    private static final Pattern UNCLOSED_BRACKET = Pattern.compile("[(\\[].*$");
    /** 글자·숫자가 아닌 것(공백, 문장부호, 기호). 한글·영문 외의 글자(한자·가나 등)는 남긴다. */
    private static final Pattern NOT_LETTER_OR_DIGIT = Pattern.compile("[^\\p{L}\\p{N}]");

    private WorkKeyNormalizer() {
    }

    public static String workKey(String title, String firstAuthor) {
        return cut(normalize(title), TITLE_MAX) + SEPARATOR + cut(normalize(firstAuthor), AUTHOR_MAX);
    }

    /** 제목·저자 공통. 괄호를 지운 결과가 비면(전체가 괄호 안) 괄호를 지우지 않은 값으로 만든다. */
    static String normalize(String value) {
        String text = unify(value);
        String result = squeeze(removeBrackets(text));
        return result.isEmpty() ? squeeze(text) : result;
    }

    /** NFKC로 전각 괄호·호환 문자를 보통 문자로 맞추고 소문자로 바꾼다. */
    private static String unify(String value) {
        if (value == null) {
            return "";
        }
        return Normalizer.normalize(value, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    }

    private static String removeBrackets(String text) {
        String previous;
        String current = text;
        do {
            previous = current;
            current = CLOSED_BRACKET.matcher(current).replaceAll(" ");
        } while (!current.equals(previous));
        return UNCLOSED_BRACKET.matcher(current).replaceAll("");
    }

    private static String squeeze(String text) {
        return NOT_LETTER_OR_DIGIT.matcher(text).replaceAll("");
    }

    private static String cut(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}

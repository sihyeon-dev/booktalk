package com.booktalk.book.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 작품 구분값 정규화 (db-design.md 2장). 제목·저자는 대부분 2026-11-30에 카카오 책 검색으로 실제로 받은 값이고,
 * 일부(전각 괄호, 대괄호, 일본어 제목, 영문 대소문자, 길이·괄호만 있는 제목)는 규칙 확인용으로 만든 값이다.
 * 같은 작품의 여러 판본(번역자·출판사·개정판·초판본·미니북)이 묶이고, 다른 작품은 묶이지 않는지 본다.
 */
class WorkKeyNormalizerTest {

    private static String key(String title, String author) {
        return WorkKeyNormalizer.workKey(title, author);
    }

    // ---------- 같은 작품으로 묶여야 하는 것 ----------

    @Test
    void 어린_왕자_여러_출판사_번역자_초판본_미니북은_한_작품() {
        String expected = "어린왕자::앙투안드생텍쥐페리";
        String author = "앙투안 드 생텍쥐페리";

        assertThat(key("어린 왕자", author)).isEqualTo(expected);                                   // 열린책들(황현산)
        assertThat(key("어린 왕자(초판본)(1943년 오리지널 초판본 표지디자인)", author)).isEqualTo(expected); // 더스토리
        assertThat(key("어린왕자(미니북)", author)).isEqualTo(expected);                              // 더클래식, 띄어쓰기 다름
        assertThat(key("어린 왕자(Le Petit Prince)(교보문고 특별판)", author)).isEqualTo(expected);    // 원제가 괄호 안
        assertThat(key("어린 왕자(양장본 HardCover)", author)).isEqualTo(expected);
        // 카카오가 긴 제목을 잘라 보내 괄호가 닫히지 않음
        assertThat(key("어린 왕자(별책부록1권포함)(마음으로 읽는 더클래식 고전 명작 시리즈 2...", author))
                .isEqualTo(expected);
    }

    @Test
    void 데미안_번역본_리커버_특별판은_한_작품() {
        String expected = key("데미안", "헤르만 헤세");

        assertThat(key("데미안(리커버 한정판)(블랙벨벳 에디션)", "헤르만 헤세")).isEqualTo(expected);
        assertThat(key("데미안(문학동네 30주년 기념 특별판)", "헤르만 헤세")).isEqualTo(expected);
    }

    @Test
    void 총균쇠는_쉼표_띄어쓰기가_달라도_한_작품() {
        String expected = key("총 균 쇠", "재레드 다이아몬드");

        assertThat(key("총, 균, 쇠(기프트 에디션)", "재레드 다이아몬드")).isEqualTo(expected);
        assertThat(key("총 균 쇠(출간 25주년 기념 양장판)", "재레드 다이아몬드")).isEqualTo(expected);
    }

    @Test
    void 저자_이름의_마침표_공백_대소문자_차이는_같은_저자() {
        assertThat(key("클린 코드", "로버트 C. 마틴")).isEqualTo(key("클린 코드", "로버트 C 마틴"));
        assertThat(key("Clean Code", "Robert C. Martin")).isEqualTo(key("CLEAN CODE", "robert c martin"));
    }

    @Test
    void 해리포터_같은_권은_개정판_띄어쓰기가_달라도_한_작품() {
        String expected = key("해리 포터와 마법사의 돌 1", "조앤 K. 롤링");

        assertThat(key("해리 포터와 마법사의 돌 1(해리포터 20주년 개정판)", "조앤 K. 롤링")).isEqualTo(expected);
    }

    @Test
    void 전각_괄호와_대괄호도_지운다() {
        assertThat(key("데미안（초판본）", "헤르만 헤세")).isEqualTo(key("데미안", "헤르만 헤세"));
        assertThat(key("[큰글자도서] 채식주의자", "한강")).isEqualTo(key("채식주의자", "한강"));
    }

    // ---------- 다른 작품으로 나뉘어야 하는 것 ----------

    @Test
    void 해리포터_1권_2권_한_권짜리는_서로_다른_작품() {
        String author = "조앤 K. 롤링";
        String volume1 = key("해리 포터와 마법사의 돌 1", author);
        String volume2 = key("해리 포터와 마법사의 돌 2(해리포터 20주년 개정판)", author);
        String single = key("해리 포터와 마법사의 돌(미나리마 에디션)", author);

        assertThat(volume1).isNotEqualTo(volume2).isNotEqualTo(single);
        assertThat(volume2).isNotEqualTo(single);
    }

    @Test
    void 같은_제목이라도_저자가_다르면_다른_작품() {
        assertThat(key("사피엔스", "유발 하라리")).isNotEqualTo(key("사피엔스", "마이클 브라이트"));
        assertThat(key("클린 코드", "로버트 C. 마틴")).isNotEqualTo(key("클린 코드", "설혜원"));
    }

    @Test
    void 콜론_뒤_부제는_지우지_않아_다른_책과_묶이지_않는다() {
        String sapiens = key("사피엔스", "유발 하라리");

        assertThat(key("사피엔스: 그래픽 히스토리 Vol.1", "유발 하라리")).isNotEqualTo(sapiens);
        assertThat(key("사피엔스: 그래픽 히스토리 Vol.1", "유발 하라리"))
                .isNotEqualTo(key("사피엔스 : 그래픽 히스토리 Vol.2", "유발 하라리"));
    }

    @Test
    void 제목에_다른_말이_붙은_다른_책은_묶이지_않는다() {
        assertThat(key("파이썬 클린 코드", "마리아노 아나야")).isNotEqualTo(key("클린 코드", "마리아노 아나야"));
        assertThat(key("10대를 위한 사피엔스", "벵트 에릭 엥홀름")).isNotEqualTo(key("사피엔스", "벵트 에릭 엥홀름"));
    }

    @Test
    void 한자_일본어_제목도_지워지지_않아_같은_저자의_다른_책과_섞이지_않는다() {
        // 한글·영문만 남기면 두 제목이 모두 빈 문자열이 되어 "::무라카미하루키"로 묶여 버린다.
        assertThat(key("ノルウェイの森", "무라카미 하루키")).isNotEqualTo(key("海辺のカフカ", "무라카미 하루키"));
        assertThat(key("ノルウェイの森", "무라카미 하루키")).isEqualTo("ノルウェイの森::무라카미하루키");
    }

    // ---------- 받아들인 한계 (갈라지는 경우) ----------

    @Test
    void 한계_저자_표기가_다르면_같은_작품도_갈라진다() {
        assertThat(key("어린 왕자", "생텍쥐페리")).isNotEqualTo(key("어린 왕자", "앙투안 드 생텍쥐페리"));
    }

    @Test
    void 한계_원제가_앞에_오고_우리말_제목이_괄호_안이면_갈라진다() {
        assertThat(key("Clean Code(클린 코드)", "로버트 C. 마틴")).isNotEqualTo(key("클린 코드", "로버트 C. 마틴"));
    }

    // ---------- 경계값 ----------

    @Test
    void 저자가_없으면_빈_문자열() {
        assertThat(key("데미안", null)).isEqualTo("데미안::");
        assertThat(key("데미안", "")).isEqualTo("데미안::");
    }

    @Test
    void 제목_전체가_괄호_안이면_괄호를_지우지_않은_값을_쓴다() {
        assertThat(key("(개정판)", "홍길동")).isEqualTo("개정판::홍길동");
    }

    @Test
    void 아주_긴_제목_저자도_칼럼_길이_300을_넘지_않는다() {
        String key = key("가".repeat(255), "나".repeat(255));

        assertThat(key).hasSizeLessThanOrEqualTo(300);
        assertThat(key).startsWith("가".repeat(200) + "::");
    }
}

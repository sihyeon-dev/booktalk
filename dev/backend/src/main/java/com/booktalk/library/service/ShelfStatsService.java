package com.booktalk.library.service;

import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.library.dto.ShelfStatsResponse;
import com.booktalk.library.entity.Bookshelf;
import com.booktalk.library.repository.BookshelfRepository;
import com.booktalk.library.repository.ReadingHistoryRepository;
import com.booktalk.library.repository.ReadingHistoryRepository.StatsRow;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 독서 통계 (prd.md 4.4 "월별 통계는 그 달의 완독 이력 수", api-spec.md 5.1·5.2). 읽기 전용이다.
 *
 * <p>완독일(finished_date)은 완독할 때 한국 날짜로 저장되므로(LibraryService) 그대로 월을 나눈다.
 * 같은 책을 여러 번 완독하면 이력마다 센다. 다른 사람 서재는 서재 정보와 같은 권한 규칙을 쓴다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ShelfStatsService {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    /** 고를 수 있는 가장 이른 연도. 서비스 시작 전이지만 넉넉히 둔다. */
    static final int MIN_YEAR = 2000;

    private static final int TOP_AUTHOR_SIZE = 3;

    /** Edition의 저자 구분자와 같다(", "). */
    private static final String AUTHOR_SEPARATOR = ",";

    private final LibraryService libraryService;
    private final BookshelfRepository bookshelfRepository;
    private final ReadingHistoryRepository readingHistoryRepository;

    /** 내 서재 통계. year가 null이면 올해(한국 시간). */
    public ShelfStatsResponse getMyStats(Long memberId, Integer year) {
        Bookshelf shelf = bookshelfRepository.findByMemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_REQUIRED));
        return stats(shelf, year);
    }

    /** 다른 사람(또는 내) 서재 통계. 비공개면 주인·관리자만(아니면 403 PRIVATE_SHELF). */
    public ShelfStatsResponse getStats(Long shelfId, Long viewerId, Integer year) {
        return stats(libraryService.findViewableShelf(shelfId, viewerId), year);
    }

    private ShelfStatsResponse stats(Bookshelf shelf, Integer requestedYear) {
        int thisYear = LocalDate.now(KOREA).getYear();
        int year = requestedYear == null ? thisYear : requestedYear;
        if (year < MIN_YEAR || year > thisYear) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "year는 " + MIN_YEAR + "~" + thisYear + " 사이입니다.");
        }

        List<StatsRow> rows = readingHistoryRepository.findStatsRows(
                shelf.getId(), LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));

        long[] perMonth = new long[12];
        Map<String, Long> perAuthor = new HashMap<>();
        long rereads = 0;
        for (StatsRow row : rows) {
            perMonth[row.getFinishedDate().getMonthValue() - 1]++;
            if (row.getRound() >= 2) {
                rereads++;
            }
            for (String author : authors(row.getAuthors())) {
                perAuthor.merge(author, 1L, Long::sum);
            }
        }
        long books = rows.stream().map(StatsRow::getShelfBookId).distinct().count();

        List<ShelfStatsResponse.Month> months = IntStream.rangeClosed(1, 12)
                .mapToObj(m -> new ShelfStatsResponse.Month(m, perMonth[m - 1]))
                .toList();
        List<ShelfStatsResponse.Author> topAuthors = perAuthor.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(TOP_AUTHOR_SIZE)
                .map(e -> new ShelfStatsResponse.Author(e.getKey(), e.getValue()))
                .toList();

        return new ShelfStatsResponse(year, years(shelf, thisYear), rows.size(), books, rereads, months, topAuthors);
    }

    /** 올해부터 가장 이른 완독 연도까지(내림차순). 이력이 없으면 올해만. */
    private List<Integer> years(Bookshelf shelf, int thisYear) {
        LocalDate first = readingHistoryRepository.findFirstFinishedDate(shelf.getId());
        int from = first == null ? thisYear : Math.clamp(first.getYear(), MIN_YEAR, thisYear);
        return IntStream.iterate(thisYear, y -> y >= from, y -> y - 1).boxed().toList();
    }

    private static List<String> authors(String joined) {
        if (joined == null || joined.isBlank()) {
            return List.of();
        }
        return Arrays.stream(joined.split(AUTHOR_SEPARATOR))
                .map(String::strip)
                .filter(name -> !name.isEmpty())
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();
    }
}

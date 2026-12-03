package com.booktalk.library.service;

import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.library.dto.Placement;
import com.booktalk.library.dto.ShelfItemPlacementRequest;
import com.booktalk.library.dto.ShelfItemResponse;
import com.booktalk.library.dto.ShelfResponse;
import com.booktalk.library.dto.UnlockedResponse;
import com.booktalk.library.entity.Bookshelf;
import com.booktalk.library.entity.Item;
import com.booktalk.library.entity.ShelfItem;
import com.booktalk.library.entity.PlacementSurface;
import com.booktalk.library.entity.ShelfStage;
import com.booktalk.library.repository.BookshelfRepository;
import com.booktalk.library.repository.ItemRepository;
import com.booktalk.library.repository.ShelfItemRepository;
import com.booktalk.library.support.ShelfProperties;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 서재 꾸미기 (prd.md 4.4, api-spec.md 5.1): 성장 단계, 아이템 해금, 자유 배치(shelf-3d.md 6.2). item·shelf_item은 이 서비스만 다룬다.
 *
 * <p>아이템이 열렸는지는 언제나 최고 읽은 권수와 단계로 계산한다(Item.isUnlockedAt). shelf_item 행은 "얻은 기록과
 * 놓은 곳"이고, 완독으로 새로 열릴 때(또는 행이 없던 열린 아이템을 처음 놓을 때) 만든다. 그래서 꾸미기 전부터 조건을
 * 채운 서재는 다음 완독 때 그동안 열린 아이템을 한꺼번에 받는다(api-spec.md 5.1).
 *
 * <p>여기서 내려주는 값은 단계·놓은 곳(면·좌표)·아이템 코드뿐이고, 그것을 어떤 그림(2D·3D)으로 그릴지는 프론트가 정한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ShelfDecorService {

    private final ItemRepository itemRepository;
    private final ShelfItemRepository shelfItemRepository;
    private final BookshelfRepository bookshelfRepository;
    private final ShelfProperties shelfProperties;

    /** 서재 정보의 decor: 단계, 다음 단계, 방에 놓인 아이템(해금 순서) */
    public ShelfResponse.Decor decor(Bookshelf shelf) {
        List<Integer> thresholds = shelfProperties.stageThresholds();
        ShelfStage stage = stageOf(shelf);
        ShelfStage next = stage.next();
        List<ShelfResponse.PlacedItem> placed = shelfItemRepository.findWithItemByShelfId(shelf.getId()).stream()
                .filter(ShelfItem::isPlaced)
                .sorted(Comparator.comparingInt(shelfItem -> shelfItem.getItem().getSortOrder()))
                .map(shelfItem -> new ShelfResponse.PlacedItem(shelfItem.getItem().getId(), shelfItem.getItem().getCode(),
                        shelfItem.getItem().getName(), shelfItem.getItem().getSlotType(), Placement.of(shelfItem)))
                .toList();
        return new ShelfResponse.Decor(stage, shelf.getMaxReadCount(),
                next == null ? null : new ShelfResponse.NextStage(next, next.requiredReadCount(thresholds)),
                placed);
    }

    /** 아이템 전부(잠긴 것 포함, 해금 순서)와 열렸는지·놓은 곳 */
    public List<ShelfItemResponse> getMyItems(Long memberId) {
        Bookshelf shelf = bookshelfRepository.findByMemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_REQUIRED));
        ShelfStage stage = stageOf(shelf);
        Map<Long, ShelfItem> owned = ownedByItemId(shelf);
        return itemRepository.findAllByOrderBySortOrderAsc().stream()
                .map(item -> {
                    ShelfItem shelfItem = owned.get(item.getId());
                    boolean unlocked = item.isUnlockedAt(shelf.getMaxReadCount(), stage);
                    return ShelfItemResponse.of(item, unlocked, unlocked ? Placement.of(shelfItem) : null);
                })
                .toList();
    }

    /**
     * 아이템 놓기·옮기기(면·좌표·회전) 또는 보관함으로 빼기(surface null). 서재 행을 먼저 잠가 같은 서재의 배치가 차례로 바뀐다.
     * 없는 아이템 404, 아직 열리지 않았으면 400 ITEM_LOCKED, 없는 면·아이템 종류와 맞지 않는 면·좌표 빠짐·방 밖 좌표·
     * 45도 단위가 아닌 회전(돌릴 수 없는 면은 0만)은 400 SLOT_NOT_ALLOWED. 물건끼리 겹치는지는 프론트가 막는다
     * (방·가구 크기를 서버가 알 필요가 없게, shelf-3d.md 6.2).
     */
    @Transactional
    public ShelfItemResponse placeItem(Long memberId, Long itemId, ShelfItemPlacementRequest request) {
        Bookshelf shelf = bookshelfRepository.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_REQUIRED));
        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        ShelfStage stage = stageOf(shelf);
        if (!item.isUnlockedAt(shelf.getMaxReadCount(), stage)) {
            throw new BusinessException(ErrorCode.ITEM_LOCKED);
        }
        ShelfItem shelfItem = ownedByItemId(shelf).get(itemId);
        if (shelfItem == null) {
            shelfItem = shelfItemRepository.save(ShelfItem.acquire(shelf, item, LocalDateTime.now()));
        }
        if (request.surface() == null) {
            shelfItem.store();
            return ShelfItemResponse.of(item, true, null);
        }
        PlacementSurface surface = PlacementSurface.parse(request.surface());
        if (surface == null || !surface.accepts(item.getSlotType())) {
            throw new BusinessException(ErrorCode.SLOT_NOT_ALLOWED, "이 물건은 그 면에 놓을 수 없습니다.");
        }
        int rotation = request.rotation() == null ? 0 : request.rotation();
        if (request.x() == null || request.y() == null || request.z() == null
                || !surface.isValid(request.x(), request.y(), request.z(), rotation)) {
            throw new BusinessException(ErrorCode.SLOT_NOT_ALLOWED, "방 안의 위치와 45도 단위 회전으로 놓아 주세요.");
        }
        shelfItem.placeAt(surface, request.x(), request.y(), request.z(), rotation);
        return ShelfItemResponse.of(item, true, Placement.of(shelfItem));
    }

    /**
     * 완독 기록 직후 LibraryService가 같은 트랜잭션(서재 행 잠금 안)에서 부른다.
     * 지금 열려 있는데 아직 얻은 기록이 없는 아이템을 보관함에 넣고, 그 목록을 해금 순서로 돌려준다.
     */
    @Transactional
    public List<UnlockedResponse.Item> unlockNewItems(Bookshelf shelf) {
        ShelfStage stage = stageOf(shelf);
        Map<Long, ShelfItem> owned = ownedByItemId(shelf);
        LocalDateTime now = LocalDateTime.now();
        List<Item> newlyUnlocked = itemRepository.findAllByOrderBySortOrderAsc().stream()
                .filter(item -> !owned.containsKey(item.getId()))
                .filter(item -> item.isUnlockedAt(shelf.getMaxReadCount(), stage))
                .toList();
        shelfItemRepository.saveAll(newlyUnlocked.stream()
                .map(item -> ShelfItem.acquire(shelf, item, now))
                .toList());
        return newlyUnlocked.stream()
                .map(item -> new UnlockedResponse.Item(item.getId(), item.getCode(), item.getName()))
                .toList();
    }

    private ShelfStage stageOf(Bookshelf shelf) {
        return ShelfStage.of(shelf.getMaxReadCount(), shelfProperties.stageThresholds());
    }

    private Map<Long, ShelfItem> ownedByItemId(Bookshelf shelf) {
        return shelfItemRepository.findWithItemByShelfId(shelf.getId()).stream()
                .collect(Collectors.toMap(shelfItem -> shelfItem.getItem().getId(), Function.identity()));
    }
}

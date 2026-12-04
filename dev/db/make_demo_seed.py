"""시연용 데모 데이터 SQL(04_demo_seed.sql)을 만든다.

    python -X utf8 dev/db/make_demo_seed.py      (저장소 루트에서)

- 책 정보는 demo_books.json(카카오 책 검색 결과를 저장해 둔 것)에서 읽는다. 카카오 API를 다시 부르지 않는다.
- 회원·서재·대화방·글 같은 내용은 이 파일 아래쪽의 데이터 목록에서 고친다. 고친 뒤 다시 실행해 SQL을 새로 만든다.
- 만든 SQL은 데모 회원(@demo.booktalk.dev)과 그들이 만든 데이터만 지우고 다시 넣는다. 다른 회원의 데이터와
  work·edition·item 행은 지우지 않는다(실제 회원의 방·서재가 같은 책을 가리킬 수 있다).
- 날짜는 실행 시각 기준 상대값(NOW() - INTERVAL)이라, 시연 직전에 다시 넣어도 "최근 활동"처럼 보인다.
- 비밀번호 해시는 파일에 적지 않는다. 실행할 때 @demo_pw_hash 변수로 받는다(run_demo_seed.ps1).
"""
import json
import random
import re
import unicodedata
from pathlib import Path

HERE = Path(__file__).resolve().parent
OUT = HERE / "04_demo_seed.sql"
DOMAIN = "demo.booktalk.dev"

# 백엔드 설정과 같은 값 (application.yml booktalk.shelf.stage-thresholds, V2~V5 아이템)
STAGE_THRESHOLDS = (6, 21)
STAGES = ["DESK", "SMALL_SHELF", "LIBRARY"]
ITEMS = [  # code, unlock_value(최고 읽은 권수), min_stage
    ("POSTCARD_FRAME", 1, "DESK"),
    ("FLOOR_LAMP", 3, "DESK"),
    ("VASE", 5, "DESK"),
    ("SIDE_TABLE", 10, "SMALL_SHELF"),
    ("ARMCHAIR", 16, "SMALL_SHELF"),
]
SPINE_COLORS = ["#2E4A6B", "#7A2E3A", "#2F5D50", "#C9A24A", "#D9CBB0", "#4B3F6B", "#A4512F", "#8FA7A0"]

random.seed(20261204)
books = {b["q"]: b for b in json.loads((HERE / "demo_books.json").read_text(encoding="utf-8"))}


# ---------------------------------------------------------------- 백엔드 규칙 재현

def work_key(title, first_author):
    """WorkKeyNormalizer.workKey와 같은 결과를 낸다(같은 책을 나중에 검색해 담아도 작품이 둘로 갈라지지 않게)."""
    def normalize(value):
        text = unicodedata.normalize("NFKC", value or "").lower()
        current = text
        while True:
            nxt = re.sub(r"\([^()\[\]]*\)|\[[^()\[\]]*]", " ", current)
            if nxt == current:
                break
            current = nxt
        current = re.sub(r"[(\[].*$", "", current, flags=re.S)
        squeeze = lambda s: "".join(ch for ch in s if unicodedata.category(ch)[0] in "LN")
        result = squeeze(current)
        return result if result else squeeze(text)
    return normalize(title)[:200] + "::" + normalize(first_author)[:98]


assert work_key("어린 왕자(초판본)(1943년 오리지널 초판본 표지디자인)", "앙투안 드 생텍쥐페리") == "어린왕자::앙투안드생텍쥐페리"


def stage_of(read_count):
    stage = 0
    for i, t in enumerate(STAGE_THRESHOLDS, start=1):
        if read_count >= t:
            stage = i
    return stage


def spine(isbn13):
    return SPINE_COLORS[int(isbn13) % len(SPINE_COLORS)]


# ---------------------------------------------------------------- SQL 도우미

def q(value):
    if value is None:
        return "NULL"
    if isinstance(value, bool):
        return "TRUE" if value else "FALSE"
    if isinstance(value, int):
        return str(value)
    return "'" + str(value).replace("\\", "\\\\").replace("'", "''") + "'"


def ago(minutes):
    """실행 시각에서 minutes분 전 (DATETIME(6))"""
    return f"NOW(6) - INTERVAL {int(minutes)} MINUTE"


def days_ago_date(days):
    return f"CURDATE() - INTERVAL {int(days)} DAY"


DAY = 24 * 60
HOUR = 60


def member_id(key):
    return f"@m_{key}"


def edition_id(book_q):
    return f"(SELECT id FROM edition WHERE isbn13 = {q(books[book_q]['isbn13'])})"


def work_id(book_q):
    return f"(SELECT work_id FROM edition WHERE isbn13 = {q(books[book_q]['isbn13'])})"


# ---------------------------------------------------------------- 데모 데이터
# 회원: key, 이메일 앞부분, 닉네임(20자 이하), 역할, 가입한 지 며칠, 서재 공개
MEMBERS = [
    ("admin", "admin", "북톡운영자", "ADMIN", 200, False),
    ("presenter", "presenter", "시연자", "USER", 120, True),
    ("dust", "dust", "책먼지", "USER", 190, True),
    ("dawn", "dawn", "새벽독서", "USER", 170, True),
    ("underline", "underline", "밑줄긋는사람", "USER", 150, True),
    ("collector", "collector", "문장수집가", "USER", 140, True),
    ("sf", "sf", "SF덕후", "USER", 110, True),
    ("turner", "turner", "페이지터너", "USER", 95, True),
    ("devk", "devk", "개발자K", "USER", 80, True),
    ("cat", "cat", "고양이와책", "USER", 60, True),
    ("slow", "slow", "느린독자", "USER", 45, False),
    ("ad", "ad", "책할인알림", "USER", 6, False),
]
JOINED = {m[0]: m[4] for m in MEMBERS}
NICK = {m[0]: m[2] for m in MEMBERS}

ALL_BOOKS = list(books.keys())

# 서재: key -> 책 목록. (책, 상태, 완독 횟수, 한줄평). 상태 D=완독, R=읽는 중, B=읽기 전
# R이면서 완독 횟수가 있으면 "다시 읽는 중"이다.
SHELVES = {
    # 시연자: 5권 완독 → 지금 읽는 「지구 끝의 온실」을 완독 처리하면 6권이 되어 '작은 책장'으로 바뀐다(시연 포인트)
    "presenter": [
        ("소년이 온다", "D", 1, "읽는 내내 숨을 고르게 쉬기 어려웠다."),
        ("아몬드", "D", 1, "감정을 배우는 소년의 이야기, 마지막 장이 오래 남는다."),
        ("어린 왕자", "D", 2, "어른이 되어 다시 읽으니 장미가 다르게 보였다."),
        ("불편한 편의점", "D", 1, None),
        ("달러구트 꿈 백화점", "D", 1, "잠들기 전에 한 챕터씩 읽기 좋은 책"),
        ("지구 끝의 온실", "R", 0, None),
        ("사피엔스", "B", 0, None),
        ("페스트", "B", 0, None),
    ],
    # 책먼지: 24권 완독 → '도서관' 단계, 아이템 5개 모두 해금
    "dust": [(b, "D", 2 if i % 5 == 0 else 1, None) for i, b in enumerate([
        "채식주의자", "소년이 온다", "작별하지 않는다", "아몬드", "82년생 김지영", "파친코", "어린 왕자", "1984",
        "동물농장", "사피엔스", "총 균 쇠", "코스모스", "이기적 유전자", "나미야 잡화점의 기적", "노르웨이의 숲",
        "인간 실격", "멋진 신세계", "위대한 개츠비", "이방인", "페스트", "호밀밭의 파수꾼", "물고기는 존재하지 않는다",
        "지구 끝의 온실", "우리가 빛의 속도로 갈 수 없다면",
    ])] + [
        ("데미안", "R", 1, "새는 알에서 나오려고 투쟁한다. 세 번째 읽는 중"),
        ("해리 포터와 마법사의 돌", "R", 0, None),
        ("미움받을 용기", "B", 0, None),
        ("트렌드 코리아 2026", "B", 0, None),
    ],
    # 새벽독서: 12권 → '작은 책장', 협탁까지 해금
    "dawn": [(b, "D", 1, None) for b in [
        "미움받을 용기", "죽고 싶지만 떡볶이는 먹고 싶어", "불편한 편의점", "달러구트 꿈 백화점", "아몬드",
        "나미야 잡화점의 기적", "어린 왕자", "데미안", "돈의 속성", "물고기는 존재하지 않는다", "트렌드 코리아 2026", "채식주의자",
    ]] + [("사피엔스", "R", 0, "출근길 지하철에서 20쪽씩"), ("파친코", "R", 0, None), ("코스모스", "B", 0, None)],
    "underline": [(b, "D", 1, None) for b in [
        "소년이 온다", "작별하지 않는다", "채식주의자", "데미안", "인간 실격", "이방인", "노르웨이의 숲", "위대한 개츠비",
    ]] + [("1984", "R", 0, None), ("페스트", "B", 0, None)],
    "collector": [(b, "D", 1, None) for b in ["어린 왕자", "데미안", "이방인", "미움받을 용기", "호밀밭의 파수꾼"]]
    + [("멋진 신세계", "R", 0, None), ("노르웨이의 숲", "B", 0, None)],
    "sf": [(b, "D", 1, None) for b in ["지구 끝의 온실", "우리가 빛의 속도로 갈 수 없다면", "1984", "멋진 신세계"]]
    + [("코스모스", "R", 0, None), ("이기적 유전자", "B", 0, None)],
    "turner": [(b, "D", 1, None) for b in ["해리 포터와 마법사의 돌", "나미야 잡화점의 기적", "달러구트 꿈 백화점"]]
    + [("파친코", "R", 0, None), ("총 균 쇠", "B", 0, None)],
    "devk": [(b, "D", 1, None) for b in ["클린 코드", "객체지향의 사실과 오해", "돈의 속성"]]
    + [("사피엔스", "R", 0, None), ("코스모스", "B", 0, None)],
    "cat": [(b, "D", 1, None) for b in ["불편한 편의점", "아몬드"]]
    + [("어린 왕자", "B", 0, None), ("동물농장", "B", 0, None)],
    "slow": [("어린 왕자", "D", 1, None), ("데미안", "R", 0, None)],
}
REVIEWS = {
    ("dust", "소년이 온다"): "두 번 읽었고, 두 번 다 같은 페이지에서 멈췄다.",
    ("dust", "1984"): "지금 읽어도 전혀 낡지 않은 디스토피아",
    ("dust", "코스모스"): "밤하늘을 보는 눈이 바뀌는 책",
    ("dust", "파친코"): "4대에 걸친 이야기인데 한 사람의 인생처럼 읽힌다.",
    ("dawn", "미움받을 용기"): "타인의 과제를 내려놓는 연습",
    ("dawn", "돈의 속성"): "돈을 인격체로 대하라는 말이 인상적",
    ("underline", "작별하지 않는다"): "눈 내리는 장면마다 밑줄을 그었다.",
    ("collector", "이방인"): "오늘 엄마가 죽었다. 첫 문장이 전부를 말한다.",
    ("sf", "지구 끝의 온실"): "한국 SF가 이렇게 따뜻할 수 있다니",
    ("devk", "클린 코드"): "함수는 한 가지만 해야 한다. 팀 코드 리뷰 기준이 됐다.",
    ("devk", "객체지향의 사실과 오해"): "객체는 협력하는 존재라는 관점이 생겼다.",
}

# 놓아 둔 아이템(나머지 해금 아이템은 보관함에 둔다): shelf -> [(code, surface, x, y, z, rotation)]
# 좌표 범위는 frontend/src/components/shelf3d/placement.js의 surfaceAreas를 따른다(방 가운데 바닥이 원점).
PLACED = {
    "dust": [
        ("ARMCHAIR", "FLOOR", 2.25, 0, 0.75, 315),
        ("SIDE_TABLE", "FLOOR", 2.75, 0, -0.5, 0),
        ("FLOOR_LAMP", "FLOOR", -2.75, 0, -1.5, 0),
        ("VASE", "FLOOR", -2.25, 0, 0.5, 0),
        ("POSTCARD_FRAME", "WALL", -2.6, 2.2, -2.48, 0),
    ],
    "dawn": [
        ("FLOOR_LAMP", "FLOOR", 2.5, 0, -1.5, 0),
        ("POSTCARD_FRAME", "WALL", 2.6, 2.0, -2.48, 0),
    ],
    "presenter": [("POSTCARD_FRAME", "WALL", -2.6, 2.0, -2.48, 0)],
}

GUESTBOOK = [  # 서재 주인, 쓴 사람, 내용, 몇 분 전
    ("dust", "dawn", "도서관 단계라니… 책장 구경만 해도 배불러요. 파친코 추천 감사합니다!", 3 * DAY),
    ("dust", "underline", "소년이 온다 한줄평 보고 저도 다시 꺼내 읽었어요.", 9 * DAY),
    ("dust", "presenter", "안락의자 배치가 너무 아늑해요. 저도 빨리 열고 싶네요 ㅎㅎ", 20 * HOUR),
    ("dust", "sf", "SF 칸이 따로 있으면 좋겠어요! 김초엽 두 권 다 있으시네요", 14 * DAY),
    ("dawn", "cat", "출근길 독서 루틴 멋져요. 저도 따라 해 볼게요.", 2 * DAY),
    ("dawn", "dust", "돈의 속성 한줄평 공감합니다.", 6 * DAY),
    ("presenter", "dust", "작은 책장까지 한 권 남았네요! 지구 끝의 온실 다 읽으면 알려 주세요.", 1 * DAY),
    ("presenter", "collector", "어린 왕자 두 번 읽으신 거 저랑 같네요 :)", 4 * DAY),
    ("underline", "collector", "밑줄 그은 문장들 대화방에도 공유해 주세요!", 5 * DAY),
    ("devk", "dust", "개발 책 서재 신선해요. 객체지향의 사실과 오해 담아 갑니다.", 3 * DAY),
]
SHELF_LIKES = {  # 서재 주인 -> 좋아요 누른 사람
    "dust": ["dawn", "underline", "collector", "sf", "turner", "devk", "cat", "presenter"],
    "dawn": ["dust", "cat", "turner", "presenter", "collector"],
    "underline": ["dust", "collector", "dawn"],
    "presenter": ["dust", "dawn", "collector"],
    "collector": ["underline", "dust"],
    "sf": ["dust", "devk"],
    "devk": ["dust"],
    "turner": ["cat"],
}

# 대화방: key, 책, 만든 사람, 제목(30자 이하), 태그(최대 3), 최대 인원, 상태, 만든 지 몇 분, 참여자(들어온 순서), 메시지
# 메시지: (보낸 사람, 내용, 앞 메시지와의 간격(분))
ROOMS = [
    dict(key="boy", book="소년이 온다", creator="underline", title="12월에 다시 읽는 소년이 온다",
         tags=["한강", "함께읽기", "현대사"], max=20, status="OPEN", created=4 * DAY,
         members=["dust", "presenter", "collector", "dawn", "cat", "slow"],
         msgs=[
             ("underline", "이번 주는 1장 '어린 새'까지 읽고 이야기 나눠요.", 30),
             ("dust", "저는 두 번째 읽는 건데 동호 시점이 처음보다 훨씬 아프게 읽혀요.", 25),
             ("presenter", "처음 읽어요. 2인칭 '너'로 쓰인 게 낯설었는데 읽다 보니 그게 더 가까이 느껴지네요.", 40),
             ("collector", "맞아요. 독자를 그 자리에 세워 두는 느낌이에요.", 8),
             ("underline", "작가님이 인터뷰에서 그 시점을 고른 이유를 말한 적이 있는데, 나중에 찾아서 공유할게요.", 15),
             ("dawn", "저는 아직 절반이에요 ㅠ 스포 조심해 주세요!", 300),
             ("dust", "넵 2장부터는 다음 주에 이야기해요.", 12),
             ("cat", "늦게 합류했어요. 오늘 밤에 1장 읽고 올게요.", 600),
             ("presenter", "1장 마지막 문단은 소리 내서 읽어 보니 또 다르더라고요.", 900),
             ("underline", "좋은 방법이네요. 다음 모임 때 한 사람씩 좋아하는 문단 낭독해 볼까요?", 20),
             ("collector", "찬성입니다!", 3),
             ("dust", "좋아요. 저는 '왜 태극기로 관을 감싸는 걸까' 그 부분 고를게요.", 6),
             ("slow", "조용히 읽고만 있었는데 낭독 저도 참여하고 싶어요.", 180),
             ("underline", "환영해요! 금요일 밤 9시에 이 방에서 해요.", 10),
             ("presenter", "금요일까지 2장까지 다 읽어 올게요.", 1200),
         ]),
    dict(key="1984", book="1984", creator="sf", title="빅브라더는 지금도 보고 있을까",
         tags=["디스토피아", "고전"], max=15, status="OPEN", created=6 * DAY,
         members=["dust", "underline", "collector", "devk"],
         msgs=[
             ("sf", "1984를 지금 읽으면 어떤 장면이 제일 현실적으로 느껴지세요?", 20),
             ("devk", "텔레스크린이요. 집 안의 스마트 스피커가 자꾸 떠올라서요.", 35),
             ("dust", "저는 신어(Newspeak)요. 말을 줄이면 생각도 줄어든다는 설정이 무서워요.", 22),
             ("underline", "'전쟁은 평화, 자유는 예속, 무지는 힘' 이 구호를 처음 봤을 때 소름이었어요.", 50),
             ("collector", "윈스턴이 일기 쓰는 장면에서 기록한다는 것 자체가 저항이라는 게 와닿았어요.", 240),
             ("sf", "그래서 이 방 이름도 '지금도 보고 있을까'로 지었어요 ㅎㅎ", 30),
             ("devk", "다음엔 멋진 신세계랑 비교해서 이야기해 봐도 재밌겠네요.", 600),
             ("sf", "좋아요! 감시로 통제하는 사회 vs 쾌락으로 통제하는 사회.", 15),
             ("dust", "닐 포스트먼 '죽도록 즐기기'도 같이 보면 좋아요.", 40),
         ]),
    dict(key="sapiens", book="사피엔스", creator="dawn", title="사피엔스 한 챕터씩 같이 읽기",
         tags=["벽돌책", "인문", "완독챌린지"], max=30, status="OPEN", created=10 * DAY,
         members=["devk", "presenter", "turner", "dust"],
         msgs=[
             ("dawn", "하루 한 챕터씩, 읽은 날은 여기에 '완료' 남기기로 해요!", 10),
             ("devk", "1부 인지혁명 완료. 허구를 믿는 능력이 협력의 기반이라는 게 핵심이네요.", 1400),
             ("turner", "완료! 돈이나 국가도 '상상의 질서'라는 부분이 신선했어요.", 200),
             ("presenter", "저도 완료했어요. 분량이 많아서 주말에 몰아서 읽었네요.", 1500),
             ("dawn", "2부 농업혁명은 '역사상 최대의 사기'라는 표현이 강렬하죠.", 1300),
             ("dust", "밀이 인간을 길들였다는 관점 처음 봤을 때 충격이었어요.", 60),
             ("devk", "2부 완료. 오늘은 회사에서 점심시간에 읽었습니다.", 1500),
             ("dawn", "다들 대단해요. 이번 주말에 3부 같이 시작해요!", 90),
         ]),
    dict(key="greenhouse", book="지구 끝의 온실", creator="sf", title="김초엽 SF 이야기방",
         tags=["SF", "한국소설"], max=6, status="OPEN", created=3 * DAY,
         members=["presenter", "dust", "devk", "turner"],
         msgs=[
             ("sf", "모스바나가 퍼지는 장면 묘사 너무 좋지 않나요?", 15),
             ("dust", "더스트 폴 이후 세계관이 디테일해서 영화로 보고 싶어요.", 30),
             ("presenter", "지금 절반쯤 읽고 있어요. 나오미랑 아영 시점이 번갈아 나오는 게 좋네요.", 120),
             ("devk", "'우리가 빛의 속도로…'보다 장편이라 더 몰입됐어요.", 400),
             ("turner", "정원이 '연결'의 상징처럼 느껴졌어요.", 70),
             ("sf", "이 방은 6명 정원이라 한 자리 남았어요. 김초엽 좋아하시는 분 환영!", 20),
         ]),
    dict(key="clean", book="클린 코드", creator="devk", title="개발자 북클럽: 클린 코드",
         tags=["개발", "스터디"], max=10, status="OPEN", created=8 * DAY,
         members=["sf", "turner"],
         msgs=[
             ("devk", "이번 주 범위는 2장 의미 있는 이름, 3장 함수입니다.", 10),
             ("sf", "'함수는 한 가지만 해야 한다' 읽고 제 코드 보니 반성하게 되네요 ㅋㅋ", 600),
             ("turner", "변수 이름에 타입 붙이는 습관 버리기로 했어요.", 300),
             ("devk", "다음 주는 4장 주석. '나쁜 코드에 주석을 달지 마라, 새로 짜라' 기대됩니다.", 1000),
         ]),
    dict(key="demian", book="데미안", creator="collector", title="데미안 완독 모임",
         tags=["고전", "완독"], max=10, status="ENDED", created=40 * DAY,
         members=["underline", "dust", "slow"],
         msgs=[
             ("collector", "이번 달 데미안 완독 모임 시작합니다. 2주 동안 같이 읽어요.", 10),
             ("underline", "싱클레어가 두 세계 사이에서 흔들리는 장면부터 몰입됐어요.", 2000),
             ("dust", "아프락사스 부분은 세 번째 읽어도 어렵네요.", 3000),
             ("slow", "천천히 따라가고 있어요. 다들 감사합니다.", 4000),
             ("collector", "모두 완독 축하해요! 모임은 여기서 마무리할게요. 지난 대화는 계속 볼 수 있어요.", 9000),
         ]),
    dict(key="store", book="불편한 편의점", creator="cat", title="편의점 소설 수다방",
         tags=["힐링", "한국소설"], max=8, status="OPEN", created=2 * DAY,
         members=["dawn", "presenter"],
         msgs=[
             ("cat", "독고 씨 같은 직원 있는 편의점 있으면 매일 가고 싶어요.", 5),
             ("dawn", "참참참 세트 먹어 보고 싶었어요 ㅋㅋ", 90),
             ("presenter", "따뜻한데 마냥 가볍지만은 않아서 좋았어요.", 400),
         ]),
]

# 글: key, 쓴 사람, 분류, 책(없으면 None), 제목, 내용, 몇 분 전, 조회수, 좋아요 누른 사람, 댓글[(쓴 사람, 내용, 글 뒤 몇 분)]
POSTS = [
    dict(key="p_intro", author="dust", cat="GENERAL", book=None, title="서재가 드디어 도서관 단계가 됐어요!",
         content="북톡 쓰기 시작한 지 반년 만에 완독 21권을 넘겨서 서재가 도서관으로 바뀌었어요.\n안락의자 아이템도 열려서 창가에 놓아 봤는데 생각보다 아늑하네요. 다들 몇 권째 읽고 계세요?",
         ago=5 * DAY, views=142, likes=["dawn", "underline", "collector", "sf", "presenter", "cat", "turner"],
         comments=[("dawn", "축하해요! 저는 이제 12권이라 작은 책장이에요.", 30),
                   ("presenter", "저는 5권… 한 권만 더 읽으면 작은 책장이에요!", 120),
                   ("sf", "안락의자 위치 센스 있네요 ㅎㅎ", 300)]),
    dict(key="p_rec_greenhouse", author="sf", cat="RECOMMEND", book="지구 끝의 온실", title="SF 입문으로 「지구 끝의 온실」 추천합니다",
         content="SF는 어렵다고 생각하시는 분들께 추천해요. 과학 설정보다 사람 사이의 연대에 초점이 있어서 술술 읽힙니다.\n읽고 나면 '우리가 빛의 속도로 갈 수 없다면'도 꼭 이어서 읽어 보세요.",
         ago=9 * DAY, views=98, likes=["dust", "presenter", "devk", "turner"],
         comments=[("presenter", "이 글 보고 읽기 시작했어요. 지금 절반쯤!", 2 * DAY),
                   ("turner", "단편집부터 읽는 것도 괜찮을까요?", 3 * DAY),
                   ("sf", "네 단편집이 더 가볍게 시작하기 좋아요.", 3 * DAY + 40)]),
    dict(key="p_rec_almond", author="cat", cat="RECOMMEND", book="아몬드", title="감정을 배우는 소년, 「아몬드」",
         content="감정을 잘 느끼지 못하는 소년 윤재 이야기예요. 청소년 소설로 분류되지만 어른이 읽어도 오래 남아요.\n하루 만에 다 읽었습니다.",
         ago=12 * DAY, views=76, likes=["presenter", "dawn", "collector"],
         comments=[("presenter", "저도 한 줄평에 마지막 장 이야기 썼어요. 공감합니다.", 200)]),
    dict(key="p_habit", author="dawn", cat="GENERAL", book=None, title="출근길 20쪽 독서 루틴 3개월 후기",
         content="지하철 타는 30분 동안 무조건 20쪽만 읽기로 정하고 3개월 해 봤어요.\n그렇게 12권을 읽었고, 북톡 서재에 담으니까 쌓이는 게 눈에 보여서 동기부여가 확실히 되더라고요.\n팁: 벽돌책은 '사피엔스 한 챕터씩 같이 읽기' 같은 대화방에 들어가면 포기를 덜 해요.",
         ago=7 * DAY, views=203, likes=["dust", "cat", "turner", "presenter", "devk", "collector", "underline", "sf"],
         comments=[("cat", "저도 오늘부터 해 볼게요!", 60), ("devk", "점심시간 독서도 추천합니다.", 400),
                   ("turner", "20쪽이라는 기준이 현실적이라 좋네요.", 900)]),
    dict(key="p_rec_clean", author="devk", cat="RECOMMEND", book="클린 코드", title="개발자라면 한 번은 「클린 코드」",
         content="신입 때 읽었을 때는 당연한 말 같았는데, 3년 차에 다시 읽으니 문장마다 찔리네요.\n대화방에서 한 장씩 같이 읽고 있으니 관심 있으신 분은 들어오세요.",
         ago=8 * DAY, views=64, likes=["sf", "turner"],
         comments=[("sf", "북클럽 재밌게 하고 있어요!", 100)]),
    dict(key="p_q", author="presenter", cat="GENERAL", book=None, title="회독 기록 기능 다들 쓰세요?",
         content="어린 왕자를 두 번째 완독했더니 서재에 '2회독'으로 표시되네요. 다시 읽을 때 처음과 무엇이 달랐는지 독서 기록에 남겨 두니 좋더라고요.",
         ago=2 * DAY, views=37, likes=["dust", "collector"],
         comments=[("dust", "저는 재독 가이드도 같이 써요. 다시 읽을 때 볼 포인트를 정리해 줘서 편해요.", 90),
                   ("collector", "좋은 기능이네요. 저도 데미안 다시 읽을 때 써 볼게요.", 400)]),
    dict(key="p_rec_cosmos", author="underline", cat="RECOMMEND", book="코스모스", title="겨울밤에 읽기 좋은 「코스모스」",
         content="두껍지만 천천히 한 장씩 읽기 좋아요. 창문 열고 별 한 번 보고 다시 읽고… 그런 책입니다.",
         ago=15 * DAY, views=51, likes=["dust", "sf"], comments=[]),
    dict(key="p_list", author="collector", cat="GENERAL", book=None, title="첫 문장이 좋은 소설 모아 봤어요",
         content="1. 이방인 - 오늘 엄마가 죽었다.\n2. 안나 카레니나 - 행복한 가정은 모두 비슷하다…\n3. 설국 - 국경의 긴 터널을 빠져나오자 설국이었다.\n여러분이 좋아하는 첫 문장도 댓글로 알려 주세요!",
         ago=11 * DAY, views=118, likes=["underline", "dust", "dawn", "presenter", "slow"],
         comments=[("underline", "데미안 서문도 좋아요.", 50), ("dust", "1984의 '4월의 맑고 쌀쌀한 날, 시계가 13시를 쳤다'!", 80),
                   ("slow", "저장해 두고 하나씩 읽어 볼게요.", 2000)]),
    dict(key="p_new", author="turner", cat="GENERAL", book=None, title="북톡 가입했어요. 판타지 좋아합니다",
         content="해리 포터부터 다시 정주행 중이에요. 판타지 이야기방 있으면 초대해 주세요!",
         ago=1 * DAY, views=22, likes=["cat"], comments=[("dust", "환영해요! 해리 포터 대화방 하나 열어 보세요 ㅎㅎ", 45)]),
    dict(key="p_spam", author="ad", cat="GENERAL", book=None, title="★베스트셀러 전권 90% 할인★ 지금 바로 확인",
         content="오늘만 특가! 프로필 링크에서 전자책 전권을 90% 할인된 가격에 받아 가세요!!",
         ago=20 * HOUR, views=15, likes=[], comments=[]),
]
COMMENT_EXTRA_DELETED = [("p_habit", "ad", "할인 링크 확인하세요~", 600)]  # 삭제된 댓글(목록·댓글 수에서 빠짐)

NOTICES = [  # 제목, 내용, 표시 위치, 몇 분 전
    ("북톡 정식 오픈 안내", "책 이야기를 나누는 대화방, 나만의 3D 서재, 독서 기록을 한곳에서 즐겨 보세요.\n서재에 책을 담고 완독하면 서재가 책상 → 작은 책장 → 도서관으로 자랍니다.", "BOTH", 30 * DAY),
    ("12월 함께 읽기 이벤트", "12월 한 달 동안 대화방에서 한 권을 함께 완독하면 서재 꾸미기 아이템을 더 빨리 만날 수 있어요.\n'함께읽기' 태그를 달아 대화방을 열어 주세요.", "HOME", 3 * DAY),
    ("커뮤니티 이용 규칙", "광고·도배·욕설 글은 신고를 받아 관리자가 확인 후 삭제합니다.\n책과 관련 없는 홍보 글은 올리지 말아 주세요.", "COMMUNITY", 20 * DAY),
]

READING_NOTES = [  # 회원, 책, 쪽, 인용, 생각, 출처 대화방 key, 몇 분 전
    ("presenter", "소년이 온다", "17", "네가 죽은 뒤 장례식을 치르지 못해, 내 삶이 장례식이 되었다.",
     "책 전체를 관통하는 문장 같다. 대화방에서 이 문장을 낭독하기로 했다.", "boy", 2 * DAY),
    ("presenter", "어린 왕자", "92", "네가 길들인 것에 넌 언제까지나 책임이 있어.",
     "두 번째 읽을 때는 여우보다 장미 쪽 마음이 더 이해됐다.", None, 30 * DAY),
    ("presenter", "지구 끝의 온실", "120", None, "더스트 폴 이후에도 사람들이 서로를 돌보는 방식이 인상적이다. 절반까지 읽음.", "greenhouse", 1 * DAY),
    ("dust", "1984", "48", "전쟁은 평화, 자유는 예속, 무지는 힘",
     "대화방에서 다들 이 구호를 꼽았다. 말의 뜻을 뒤집는 것만으로도 통제가 된다는 게 섬뜩하다.", "1984", 5 * DAY),
    ("dust", "데미안", "123", "새는 알에서 나오려고 투쟁한다. 알은 세계이다.",
     "세 번째 읽는 중. 이번에는 '태어나려는 자는 하나의 세계를 깨뜨려야 한다'가 다르게 읽힌다.", None, 6 * DAY),
    ("dawn", "사피엔스", "45", None, "허구를 믿는 능력이 대규모 협력을 가능하게 했다. 회사도 결국 상상의 질서일까?", "sapiens", 8 * DAY),
    ("devk", "클린 코드", "44", "함수는 한 가지를 해야 한다. 그 한 가지를 잘 해야 한다.",
     "오늘 리뷰한 PR의 메서드를 세 개로 나눴다.", "clean", 6 * DAY),
]

# 신고: 신고한 사람, 대상 종류, 대상 key, 사유, 상세, 상태, 몇 분 전
REPORTS = [
    ("dawn", "POST", "p_spam", "SPAM", "할인 광고 글입니다.", "PENDING", 18 * HOUR),
    ("dust", "POST", "p_spam", "SPAM", None, "PENDING", 15 * HOUR),
    ("cat", "POST", "p_spam", "SPAM", "링크 유도 광고예요.", "PENDING", 10 * HOUR),
    ("devk", "COMMENT", "c_deleted_ad", "SPAM", "댓글로 광고합니다.", "RESOLVED", 4 * DAY),
    ("turner", "POST", "p_list", "OFF_TOPIC", "잘못 눌렀어요", "REJECTED", 9 * DAY),
    ("slow", "ROOM", "store", "ETC", "방 제목이 책과 상관없어 보여요.", "PENDING", 6 * HOUR),
]


# ---------------------------------------------------------------- SQL 만들기

def build():
    out = []
    w = out.append
    demo = f"(SELECT id FROM member WHERE email LIKE '%@{DOMAIN}')"

    w("-- 시연용 데모 데이터. 직접 고치지 말고 make_demo_seed.py를 고친 뒤 다시 만든다.")
    w("-- 실행은 run_demo_seed.ps1로 한다(백업 → 비밀번호 해시 준비 → 이 파일 실행). 여러 번 실행해도 된다.")
    w("-- 데모 회원(@" + DOMAIN + ")과 그들이 만든 데이터만 지우고 다시 넣는다. work·edition·item과 다른 회원의 데이터는 그대로 둔다.")
    w("-- 단, 다른 회원이 데모 대화방·글·서재에 남긴 메시지·댓글·좋아요·방명록도 함께 지워진다.")
    w("SET NAMES utf8mb4;")
    w("SET time_zone = '+09:00';")
    w("-- @demo_pw_hash가 없으면 회원 INSERT가 NOT NULL 오류로 멈춘다(run_demo_seed.ps1이 넣어 준다).")
    w("START TRANSACTION;\n")

    # ---------- 지우기 (외래 키 역순)
    w("-- ========== 1. 이전 데모 데이터 지우기 ==========")
    rooms = f"(SELECT id FROM (SELECT id FROM chat_room WHERE creator_id IN {demo}) r)"
    posts = f"(SELECT id FROM (SELECT id FROM post WHERE member_id IN {demo}) p)"
    shelves = f"(SELECT id FROM (SELECT id FROM bookshelf WHERE member_id IN {demo}) s)"
    comments = f"(SELECT id FROM (SELECT id FROM comment WHERE member_id IN {demo} OR post_id IN {posts}) c)"
    for stmt in [
        f"DELETE FROM report WHERE reporter_id IN {demo} OR processed_by IN {demo}"
        f" OR (target_type = 'ROOM' AND target_id IN {rooms}) OR (target_type = 'POST' AND target_id IN {posts})"
        f" OR (target_type = 'COMMENT' AND target_id IN {comments})",
        f"DELETE FROM reading_note WHERE member_id IN {demo} OR source_room_id IN {rooms}",
        f"DELETE FROM reread_guide WHERE member_id IN {demo}",
        f"DELETE FROM chat_message WHERE sender_id IN {demo} OR room_id IN {rooms}",
        f"DELETE FROM chat_participant WHERE member_id IN {demo} OR room_id IN {rooms}",
        f"DELETE FROM chat_room_tag WHERE room_id IN {rooms}",
        f"DELETE FROM chat_room WHERE creator_id IN {demo}",
        f"DELETE FROM post_like WHERE member_id IN {demo} OR post_id IN {posts}",
        f"DELETE FROM comment WHERE member_id IN {demo} OR post_id IN {posts}",
        f"DELETE FROM post WHERE member_id IN {demo}",
        f"DELETE FROM notice WHERE admin_id IN {demo}",
        f"DELETE FROM guestbook WHERE writer_id IN {demo} OR bookshelf_id IN {shelves}",
        f"DELETE FROM bookshelf_like WHERE member_id IN {demo} OR bookshelf_id IN {shelves}",
        f"DELETE FROM shelf_item WHERE bookshelf_id IN {shelves}",
        f"DELETE FROM reading_history WHERE shelf_book_id IN (SELECT id FROM shelf_book WHERE bookshelf_id IN {shelves})",
        f"DELETE FROM shelf_book WHERE bookshelf_id IN {shelves}",
        f"DELETE FROM bookshelf WHERE member_id IN {demo}",
        f"DELETE FROM member WHERE email LIKE '%@{DOMAIN}'",
    ]:
        w(stmt + ";")
    w("")

    # ---------- 책
    w("-- ========== 2. 책 (이미 있으면 그대로 쓴다: work_key·isbn13 유니크) ==========")
    for b in books.values():
        first = b["authors"][0] if b["authors"] else None
        key = work_key(b["title"], first)
        w(f"INSERT IGNORE INTO work (work_key, title, author, created_at) VALUES "
          f"({q(key)}, {q(b['title'][:255])}, {q(first[:255] if first else None)}, {ago(200 * DAY)});")
        w(f"INSERT IGNORE INTO edition (work_id, isbn13, source, title, authors, translators, publisher, published_date,"
          f" thumbnail_url, description, price, sale_price, created_at)"
          f" SELECT id, {q(b['isbn13'])}, 'KAKAO', {q(b['title'][:255])}, {q(', '.join(b['authors'])[:500] or None)},"
          f" {q(', '.join(b['translators'])[:500] or None)}, {q(b['publisher'])}, {q(b['date'])}, {q(b['thumb'])},"
          f" {q(b['desc'][:1000] or None)}, {q(b['price'] if b['price'] >= 0 else None)},"
          f" {q(b['sale'] if b['sale'] >= 0 else None)}, {ago(200 * DAY)} FROM work WHERE work_key = {q(key)};")
    w("")

    # ---------- 회원·서재
    w("-- ========== 3. 회원과 서재 (가입하면 서재가 함께 생긴다) ==========")
    for key, local, nick, role, joined, public in MEMBERS:
        w(f"INSERT INTO member (email, password, nickname, role, created_at, updated_at) VALUES "
          f"({q(local + '@' + DOMAIN)}, @demo_pw_hash, {q(nick)}, {q(role)}, {ago(joined * DAY)}, {ago(joined * DAY)});")
        w(f"SET {member_id(key)} = LAST_INSERT_ID();")
        w(f"INSERT INTO bookshelf (member_id, is_public, created_at, updated_at) VALUES "
          f"({member_id(key)}, {q(public)}, {ago(joined * DAY)}, {ago(joined * DAY)});")
        w(f"SET @s_{key} = LAST_INSERT_ID();")
    w("")

    # ---------- 서재 책·완독 기록·아이템
    w("-- ========== 4. 서재 책, 완독 기록, 해금 아이템 ==========")
    for owner, entries in SHELVES.items():
        joined = JOINED[owner]
        span = joined - 2  # 가입 다음 날부터 오늘까지에 걸쳐 완독일을 흩는다
        rounds_total = sum(n for _, _, n, _ in entries)
        # 회독마다 완독일(며칠 전)을 정하고 오래된 것부터 책에 나눠 준다
        finish_days = sorted((random.randint(1, span) for _ in range(rounds_total)), reverse=True)
        first_finish = []  # 책마다 첫 완독일(아이템 해금 시점 계산용)
        di = 0
        for order, (book, status, n, review) in enumerate(entries, start=1):
            review = review or REVIEWS.get((owner, book))
            mine = finish_days[di:di + n]
            di += n
            added = (max(mine) + random.randint(3, 20)) if mine else random.randint(1, span)
            added = min(added, joined - 1)
            if mine:
                first_finish.append(max(mine))
            b = books[book]
            w(f"INSERT INTO shelf_book (bookshelf_id, edition_id, read_status, read_count, last_finished_date, sort_order,"
              f" one_line_review, spine_color, cover_source, cover_url, created_at, updated_at) VALUES "
              f"(@s_{owner}, {edition_id(book)}, {q('DONE' if status == 'D' else 'READING' if status == 'R' else 'BEFORE')},"
              f" {n}, {days_ago_date(min(mine)) if mine else 'NULL'}, {order}, {q(review)}, {q(spine(b['isbn13']))},"
              f" 'KAKAO', {q(b['thumb'])}, {ago(added * DAY)}, {ago((min(mine) if mine else added) * DAY)});")
            if mine:
                w("SET @sb = LAST_INSERT_ID();")
                for rnd, d in enumerate(sorted(mine, reverse=True), start=1):
                    w(f"INSERT INTO reading_history (shelf_book_id, round, finished_date, created_at) VALUES "
                      f"(@sb, {rnd}, {days_ago_date(d)}, {ago(d * DAY - 600)});")
        read_books = len(first_finish)
        stage = stage_of(read_books)
        first_finish.sort(reverse=True)  # 오래된 것부터: k번째 책을 완독한 날 아이템이 열린다
        placed = {p[0]: p for p in PLACED.get(owner, [])}
        for code, need, min_stage in ITEMS:
            if read_books >= need and stage >= STAGES.index(min_stage):
                # need번째 책을 처음 완독한 날 열린다(단계 조건의 경계값 6·21은 need보다 작거나 같아 그 전에 이미 충족)
                unlock_day = first_finish[need - 1]
                p = placed.get(code)
                surface, x, y, z, rot = (p[1:] if p else (None, None, None, None, None))
                w(f"INSERT INTO shelf_item (bookshelf_id, item_id, surface, pos_x, pos_y, pos_z, rotation, acquired_at)"
                  f" SELECT @s_{owner}, id, {q(surface)}, {q(x) if x is None else x}, {q(y) if y is None else y},"
                  f" {q(z) if z is None else z}, {q(rot)}, {ago(unlock_day * DAY - 600)} FROM item WHERE code = {q(code)};")
        assert set(placed) <= {c for c, need, ms in ITEMS if read_books >= need and stage >= STAGES.index(ms)}, owner
    w("")

    w("-- ========== 5. 서재 좋아요, 방명록 ==========")
    for owner, likers in SHELF_LIKES.items():
        for i, liker in enumerate(likers):
            w(f"INSERT INTO bookshelf_like (bookshelf_id, member_id, created_at) VALUES "
              f"(@s_{owner}, {member_id(liker)}, {ago((i + 1) * 2 * DAY + 37)});")
    for owner, writer, content, m in GUESTBOOK:
        w(f"INSERT INTO guestbook (bookshelf_id, writer_id, content, created_at) VALUES "
          f"(@s_{owner}, {member_id(writer)}, {q(content)}, {ago(m)});")
    w("")

    # ---------- 대화방
    w("-- ========== 6. 대화방, 참여자, 메시지 ==========")
    for r in ROOMS:
        t = r["created"]  # 몇 분 전
        assert len(r["title"]) <= 30 and len(r["tags"]) <= 3 and 2 <= r["max"] <= 100
        assert 1 + len(r["members"]) <= r["max"], r["key"]
        w(f"INSERT INTO chat_room (work_id, edition_id, creator_id, owner_id, title, max_members, status, created_at, updated_at)"
          f" VALUES ({work_id(r['book'])}, {edition_id(r['book'])}, {member_id(r['creator'])}, {member_id(r['creator'])},"
          f" {q(r['title'])}, {r['max']}, {q(r['status'])}, {ago(t)}, {ago(t)});")
        w(f"SET @r_{r['key']} = LAST_INSERT_ID();")
        for tag in r["tags"]:
            w(f"INSERT INTO chat_room_tag (room_id, name) VALUES (@r_{r['key']}, {q(tag)});")

        def msg(sender, mtype, content, minutes):
            w(f"INSERT INTO chat_message (room_id, sender_id, type, content, created_at) VALUES "
              f"(@r_{r['key']}, {member_id(sender) if sender else 'NULL'}, '{mtype}', {q(content)}, {ago(minutes)});")

        w(f"INSERT INTO chat_participant (room_id, member_id, joined_at) VALUES (@r_{r['key']}, {member_id(r['creator'])}, {ago(t)});")
        msg(None, "SYSTEM", f"{NICK[r['creator']]} 님이 대화방을 만들었습니다.", t)
        # 메시지는 id 순으로 보이므로, 말없이 읽기만 하는 참여자는 대화가 시작되기 전에 먼저 들어온 것으로 넣는다
        speakers = {s for s, _, _ in r["msgs"]}
        assert speakers <= set(r["members"]) | {r["creator"]}, r["key"]
        silent = [m for m in r["members"] if m not in speakers]
        assert len(silent) < r["msgs"][0][2], r["key"]
        for k, sender in enumerate(silent):
            join_t = r["created"] - (k + 1)
            w(f"INSERT INTO chat_participant (room_id, member_id, joined_at) VALUES (@r_{r['key']}, {member_id(sender)}, {ago(join_t)});")
            msg(None, "SYSTEM", f"{NICK[sender]} 님이 들어왔습니다.", join_t)
        # 말하는 참여자는 첫 발언 직전에 들어온다
        joined = {r["creator"], *silent}
        for sender, content, gap in r["msgs"]:
            t -= gap
            if sender not in joined:
                join_t = t + max(1, min(gap // 2, 30))
                w(f"INSERT INTO chat_participant (room_id, member_id, joined_at) VALUES (@r_{r['key']}, {member_id(sender)}, {ago(join_t)});")
                msg(None, "SYSTEM", f"{NICK[sender]} 님이 들어왔습니다.", join_t)
                joined.add(sender)
            msg(sender, "TALK", content, t)
        assert t > 0, r["key"]
    w("")

    # ---------- 커뮤니티
    w("-- ========== 7. 커뮤니티 글, 댓글, 좋아요, 공지 ==========")
    for p in POSTS:
        book = p["book"]
        w(f"INSERT INTO post (member_id, category, title, content, work_id, edition_id, view_count, created_at, updated_at) VALUES "
          f"({member_id(p['author'])}, {q(p['cat'])}, {q(p['title'])}, {q(p['content'])},"
          f" {work_id(book) if book else 'NULL'}, {edition_id(book) if book else 'NULL'}, {p['views']}, {ago(p['ago'])}, {ago(p['ago'])});")
        w(f"SET @p_{p['key']} = LAST_INSERT_ID();")
        for i, liker in enumerate(p["likes"]):
            w(f"INSERT INTO post_like (post_id, member_id, created_at) VALUES (@p_{p['key']}, {member_id(liker)}, {ago(p['ago'] - 20 - i * 37)});")
        for author, content, after in p["comments"]:
            assert after < p["ago"]
            w(f"INSERT INTO comment (post_id, member_id, content, created_at, updated_at) VALUES "
              f"(@p_{p['key']}, {member_id(author)}, {q(content)}, {ago(p['ago'] - after)}, {ago(p['ago'] - after)});")
    for post_key, author, content, after in COMMENT_EXTRA_DELETED:
        p = next(x for x in POSTS if x["key"] == post_key)
        w(f"INSERT INTO comment (post_id, member_id, content, deleted_at, created_at, updated_at) VALUES "
          f"(@p_{post_key}, {member_id(author)}, {q(content)}, {ago(4 * DAY - 60)}, {ago(p['ago'] - after)}, {ago(4 * DAY - 60)});")
        w("SET @c_deleted_ad = LAST_INSERT_ID();")
    for title, content, display, m in NOTICES:
        w(f"INSERT INTO notice (admin_id, title, content, display, created_at, updated_at) VALUES "
          f"(@m_admin, {q(title)}, {q(content)}, {q(display)}, {ago(m)}, {ago(m)});")
    w("")

    w("-- ========== 8. 독서 기록, 신고 ==========")
    for who, book, page, quote, thought, room, m in READING_NOTES:
        w(f"INSERT INTO reading_note (member_id, work_id, page, quote, thought, source_room_id, created_at, updated_at) VALUES "
          f"({member_id(who)}, {work_id(book)}, {q(page)}, {q(quote)}, {q(thought)}, {('@r_' + room) if room else 'NULL'},"
          f" {ago(m)}, {ago(m)});")
    for reporter, ttype, target, reason, detail, status, m in REPORTS:
        prefix = {"POST": "@p_", "ROOM": "@r_", "COMMENT": "@"}[ttype]
        done = status != "PENDING"
        w(f"INSERT INTO report (reporter_id, target_type, target_id, reason, detail, status, processed_by, processed_at, created_at)"
          f" VALUES ({member_id(reporter)}, {q(ttype)}, {prefix}{target}, {q(reason)}, {q(detail)}, {q(status)},"
          f" {'@m_admin' if done else 'NULL'}, {ago(m - 120) if done else 'NULL'}, {ago(m)});")
    w("")

    # ---------- 중복 저장 값 맞추기 (행 수에서 다시 계산)
    w("-- ========== 9. 중복 저장한 숫자를 실제 행에 맞추기 (데모 데이터만) ==========")
    w(f"UPDATE shelf_book sb JOIN (SELECT shelf_book_id, COUNT(*) c, MAX(finished_date) f FROM reading_history GROUP BY shelf_book_id) h"
      f" ON h.shelf_book_id = sb.id SET sb.read_count = h.c, sb.last_finished_date = h.f WHERE sb.bookshelf_id IN {shelves};")
    w(f"UPDATE bookshelf s SET"
      f" s.book_count = (SELECT COUNT(*) FROM shelf_book b WHERE b.bookshelf_id = s.id),"
      f" s.max_read_count = (SELECT COUNT(*) FROM shelf_book b WHERE b.bookshelf_id = s.id AND b.read_count >= 1),"
      f" s.like_count = (SELECT COUNT(*) FROM bookshelf_like l WHERE l.bookshelf_id = s.id),"
      f" s.updated_at = GREATEST(s.updated_at, IFNULL((SELECT MAX(b.updated_at) FROM shelf_book b WHERE b.bookshelf_id = s.id), s.updated_at))"
      f" WHERE s.member_id IN {demo};")
    w(f"UPDATE post p SET"
      f" p.like_count = (SELECT COUNT(*) FROM post_like l WHERE l.post_id = p.id),"
      f" p.comment_count = (SELECT COUNT(*) FROM comment c WHERE c.post_id = p.id AND c.deleted_at IS NULL)"
      f" WHERE p.member_id IN {demo};")
    w(f"UPDATE chat_room r SET r.last_message_at = (SELECT MAX(m.created_at) FROM chat_message m WHERE m.room_id = r.id AND m.type = 'TALK'),"
      f" r.updated_at = GREATEST(r.updated_at, IFNULL((SELECT MAX(m.created_at) FROM chat_message m WHERE m.room_id = r.id), r.updated_at))"
      f" WHERE r.creator_id IN {demo};")
    w("\nCOMMIT;\n")

    w("-- 결과 확인")
    w(f"SELECT m.nickname, m.role, s.is_public, s.book_count, s.max_read_count, s.like_count FROM member m"
      f" JOIN bookshelf s ON s.member_id = m.id WHERE m.email LIKE '%@{DOMAIN}' ORDER BY s.max_read_count DESC;")
    w(f"SELECT r.title, r.status, r.max_members, (SELECT COUNT(*) FROM chat_participant p WHERE p.room_id = r.id AND p.left_at IS NULL) members,"
      f" (SELECT COUNT(*) FROM chat_message m WHERE m.room_id = r.id) messages FROM chat_room r WHERE r.creator_id IN {demo};")
    return "\n".join(out) + "\n"


if __name__ == "__main__":
    OUT.write_text(build(), encoding="utf-8", newline="\n")
    print(f"{OUT.name} 생성: 책 {len(books)}권, 회원 {len(MEMBERS)}명, 대화방 {len(ROOMS)}개, 글 {len(POSTS)}개")

# 북톡(BookTalk)

같은 책을 읽은 사람들이 일정과 진행자 없이 바로 대화방에서 이야기하고, 읽은 책을 책장에 꽂아 내 서재를 만들어 공유하는 온라인 독서 커뮤니티입니다.

## 주요 기능

- **책 검색·상세**: 카카오 도서 검색 API로 책을 찾고 표지·소개·대화방 목록을 봅니다.
- **대화방**: 책마다 대화방을 열고, 같은 책을 읽은 사람과 실시간으로 대화합니다(WebSocket/STOMP).
- **내 서재**: 읽은 책을 책장에 꽂고 독서 노트를 남깁니다. 서재를 공개하면 다른 사람이 구경하고 방명록·좋아요를 남길 수 있습니다.
- **커뮤니티**: 게시글·댓글·추천·신고.
- **관리자**: 회원 조회, 글·댓글 삭제, 대화방 폐쇄, 공지, 신고 처리.
- **AI 재독 가이드** (예정): 다음에 다시 읽을 때 어떻게 읽으면 좋을지 제안합니다.

열람은 누구나 할 수 있고, 참여·작성은 로그인한 회원만 할 수 있습니다. 자세한 기능과 권한은 [prd.md](dev/docs/prd.md)를 봅니다.

## 기술 스택

| 구분 | 사용 기술 |
|---|---|
| Backend | Java 25, Spring Boot 4.2, Spring Security + JWT, Spring Data JPA, Flyway, WebSocket(STOMP), Caffeine 캐시 |
| Frontend | React 19, Vite 8, React Router, axios, @stomp/stompjs |
| DB | MySQL 8.0 |
| 외부 API | 카카오 도서 검색 API |

## 폴더 구조

```
booktalk/
├─ dev/           북톡 프로젝트 개발 폴더
│  ├─ backend/    Spring Boot 서버 (Gradle)
│  ├─ frontend/   React + Vite 화면
│  ├─ db/         DB·계정 준비 SQL
│  └─ docs/       기획·설계 문서
└─ school/        개발 과정 기록(개발기록/)
```

## 실행 방법

필요한 것: Java 25, Node.js 24, MySQL 8.0

1. **DB 준비** (처음 한 번): MySQL root 계정으로 `dev/db/00_init_db_and_user.sql`을 실행합니다. 테이블은 서버를 처음 띄울 때 Flyway가 만듭니다.
2. **비밀 값 설정**: `dev/.env.local` 파일을 만들고 아래 키를 넣습니다. 이 파일은 커밋하지 않습니다.
   ```
   KAKAO_REST_API_KEY=카카오 REST API 키
   DB_PASSWORD=booktalk_dev 계정 비밀번호
   JWT_SECRET=32바이트 이상 무작위 문자열
   ```
3. **백엔드 실행** (`http://localhost:8080`)
   ```powershell
   cd dev/backend
   ./gradlew bootRun
   ```
4. **프론트 실행** (`http://localhost:5173`)
   ```powershell
   cd dev/frontend
   npm install
   npm run dev
   ```

자세한 설정과 문제 해결은 [dev-setup.md](dev/docs/dev-setup.md)를 봅니다.

## 문서

| 문서 | 내용 |
|---|---|
| [prd.md](dev/docs/prd.md) | 기능, 권한, 화면 원칙, 데이터 모델 (기준 문서) |
| [architecture.md](dev/docs/architecture.md) | 전체 구조와 요청 흐름 |
| [개발_적용_가이드.md](dev/docs/개발_적용_가이드.md) | 백엔드 공통 설계: 3계층, 필터·인터셉터, 예외, JWT |
| [db-design.md](dev/docs/db-design.md) | 테이블 설계 |
| [api-spec.md](dev/docs/api-spec.md) | API 명세 |
| [wireframe.md](dev/docs/wireframe.md) | 화면 목록과 이동 흐름 |
| [design-system.md](dev/docs/design-system.md) | 색·글꼴·컴포넌트 규칙 |
| [dev-setup.md](dev/docs/dev-setup.md) | 개발 환경과 실행 방법 |

## 개발 방식

2명이 함께 개발합니다. 커밋 메시지와 브랜치 규칙은 [COMMIT_CONVENTION.md](COMMIT_CONVENTION.md)를 따릅니다.

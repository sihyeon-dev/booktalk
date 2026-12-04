# 북톡 배포 — 새 Windows PC에서 처음부터 띄우기 (hyunbin PC 기록)

> 배포 구성(컨테이너, nginx, 터널)의 설계와 이유는 [deploy.md](deploy.md)가 기준입니다. 이 문서는 그 구성을 **Docker가 없는 Windows PC에 처음 깔아서 공개 주소까지 연 과정**과, 그때 막힌 곳·푸는 법을 적었습니다. 2026-12-04 hyunbin PC(Windows 11 Home)에서 한 그대로입니다.
> 표시: `(미확정)`은 확인 전입니다.

## 1. 한눈에 보기

```
사용자 브라우저
   │ https://무작위.trycloudflare.com
   ▼
Cloudflare ──(노트북이 먼저 열어 둔 통로)──▶ cloudflared 컨테이너
                                              │
                                              ▼
                                   proxy (nginx, 유일한 입구)
                                    ├─ /                → frontend (빌드된 화면)
                                    └─ /api /ws /files  → backend (Spring Boot) → mysql
```

| 단계 | 한 일 | 쓴 것 |
|---|---|---|
| ① 상자에 담기 | 화면·서버·DB·nginx를 컨테이너로 묶어 명령 하나로 켬 | Docker Desktop, `dev/deploy/docker-compose.yml` |
| ② 입구 하나 | nginx가 주소 경로를 보고 화면/서버로 나눔. 화면과 API가 같은 주소라 CORS가 생기지 않음 | `dev/deploy/nginx/default.conf` |
| ③ 바깥으로 통로 | 고정 IP·공유기 설정 없이 Cloudflare가 https 공개 주소를 줌 | `cloudflared` 임시 터널(profile `quick`) |

배포 파일은 이미 `main`에 있으므로(PR #21) **코드는 고치지 않았습니다.** 이 PC에서는 프로그램 설치와 비밀 값 파일만 만들었습니다.

## 2. 설치 (처음 한 번)

필요한 것: Windows 10/11, 관리자 권한, 디스크 여유 20GB 이상(이미지·빌드 캐시).

1. **WSL2 설치** (관리자 PowerShell)

   ```powershell
   wsl --install --no-distribution
   ```

2. **Docker Desktop 설치**

   ```powershell
   winget install --id Docker.DockerDesktop --exact --source winget
   ```

   설치하면서 Docker 이용약관에 동의합니다(개인·교육용 무료). 로그인은 건너뛰어도 됩니다.

3. **'가상 머신 플랫폼' 기능 켜기** (관리자 PowerShell) — 3장 1번 문제가 나오면

   ```powershell
   dism.exe /online /enable-feature /featurename:VirtualMachinePlatform /all /norestart
   dism.exe /online /enable-feature /featurename:Microsoft-Windows-Subsystem-Linux /all /norestart
   ```

4. **재부팅** — 반드시 *진짜 재시작*으로 합니다(3장 2번). 확실한 방법:

   ```powershell
   shutdown /r /t 0
   ```

5. Docker Desktop을 열어 왼쪽 아래가 **Engine running**이 되면 준비 끝. 확인:

   ```powershell
   docker info --format '{{.ServerVersion}}'
   wsl -l -v   # docker-desktop 이 Running, VERSION 2
   ```

## 3. 막힌 곳과 푸는 법

### 3.1 Docker Desktop이 "Virtual Machine Platform is not enabled"로 멈춤
- 증상: Docker Desktop 화면에 위 문구, 왼쪽 아래 `Engine stopped`. `docker` 명령은 `dockerDesktopLinuxEngine` 파이프를 못 찾는다는 오류.
- 원인: `wsl --install --no-distribution`만으로는 이 PC에서 '가상 머신 플랫폼'이 실제로 켜지지 않았다.
- 해결: 2장 3번 명령으로 켜고 재부팅.
- BIOS 가상화는 확인하지 않아도 됐다. `systeminfo`에 "A hypervisor has been detected"가 나오면(이 PC는 VBS가 켜져 있음) 펌웨어 가상화는 이미 켜져 있는 것이다. `Win32_Processor.VirtualizationFirmwareEnabled`가 `False`로 나와도 하이퍼바이저가 떠 있으면 원래 그렇게 보인다.

### 3.2 재부팅을 두 번 해도 기능이 안 켜짐 (가장 오래 걸린 곳)
- 증상: 재부팅 뒤에도 `wsl --status`가 "가상화가 활성화되지 않은 이 컴퓨터에서는 WSL2를 시작할 수 없습니다", Docker도 같은 화면.
- 확인 방법:

  ```powershell
  Test-Path 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Component Based Servicing\RebootPending'   # True면 설치 대기
  (Get-CimInstance Win32_OperatingSystem).LastBootUpTime                                              # 실제로 다시 켜졌는지
  ```

  `C:\Windows\Logs\CBS\CBS.log`(관리자)에 `Shtd: Deferring shutdown processing at users request`, `Startup: Deferring startup processing at users request`가 찍혀 있었다.
- 원인: 두 가지가 겹쳤다.
  1. 전원 메뉴에서 **'다시 시작'만 고르면** Windows가 대기 중인 기능 설치를 미루고 재부팅만 한다('업데이트 및 다시 시작'이 따로 있을 때).
  2. **'시스템 종료' 후 다시 켜기**는 '빠른 시작' 때문에 완전히 새로 켜지지 않는다. `LastBootUpTime`이 바뀌지 않은 것으로 알 수 있다.
- 해결: `shutdown /r /t 0`(또는 '업데이트 및 다시 시작')으로 재시작 → `RebootPending`이 `False`가 되고 `docker-desktop` 배포판이 `Running`.

### 3.3 그 밖에
- PowerShell에서 `wsl` 출력이 깨지면 `$env:WSL_UTF8=1`을 먼저 실행한다.
- 설치 직후 같은 창에서 `docker`가 없다고 나오면 새 PowerShell을 연다(PATH 갱신).

## 4. 띄우기

아래는 `dev/deploy` 폴더에서 합니다.

1. **비밀 값 파일 `.env` 만들기** — `.env.example`을 복사해 채웁니다. 커밋하지 않습니다(루트 `.gitignore`).

   | 키 | 이 PC에서 넣은 값 |
   |---|---|
   | `DB_ROOT_PASSWORD`, `DB_PASSWORD`, `JWT_SECRET` | 개발용(`dev/.env.local`)과 **다른 새 무작위 값** |
   | `KAKAO_REST_API_KEY` | `dev/.env.local`과 같은 키 |
   | `GEMINI_API_KEY` | 재독 가이드용. 비워도 서버는 뜨지만 재독 가이드가 `502` |

2. **빌드·실행** (처음은 이미지를 받고 빌드하느라 몇 분)

   ```powershell
   docker compose up -d --build
   docker compose ps          # backend·frontend·mysql(healthy)·proxy 가 Up
   ```

   이 PC에서 확인: `http://localhost:8088`

3. **공개 주소 열기**

   ```powershell
   docker compose --profile quick up -d
   docker compose logs cloudflared-quick | Select-String trycloudflare
   ```

   나온 `https://….trycloudflare.com`이 공개 주소입니다. 이 PC에서는 몇 초 만에 열렸습니다.

4. **키만 바꿨을 때** — `.env`를 고친 뒤 백엔드만 다시 만듭니다. DB·터널은 그대로라 **공개 주소도 그대로**입니다.

   ```powershell
   docker compose up -d --no-deps backend
   ```

5. **내리기**: `docker compose --profile quick down` (데이터 볼륨은 남음). 데이터까지 지우려면 `down -v`.

## 5. 주소에 대해

- **임시 터널 주소는 정할 수 없고, 다시 띄울 때마다 바뀝니다.** PC를 껐다 켜거나 `cloudflared-quick` 컨테이너를 다시 만들면 새 주소가 나옵니다. 데이터(`mysql-data`·`uploads` 볼륨)는 남습니다.
- 이 PC와 Docker Desktop이 켜져 있는 동안에만 열립니다. 절전 모드에 들어가도 닫힙니다.
- `booktalk.site`처럼 원하는 이름·고정 주소를 쓰려면 도메인을 사서 고정 터널(profile `named`)을 써야 합니다. 방법은 [deploy.md](deploy.md) 2장 끝. 무료 DDNS 도메인은 이 방식에 쓸 수 없습니다. 도메인을 살지는 (미확정)입니다.

## 6. 확인한 것 (2026-12-04, hyunbin PC)

| 확인 | 결과 |
|---|---|
| 컨테이너 | 4개 + `cloudflared-quick` 기동, Flyway가 빈 DB에 테이블 생성 |
| 공개 주소 화면 | 홈·책 상세 `200`, 새로고침 경로도 화면이 나옴 |
| API (공개 주소) | `/api/rooms`·`/api/shelves`·카카오 책 검색 `200` |
| 3D 서재 파일 | `/shelf3d/models/*.glb`·`textures/*.jpg` `200` |
| 대화방 연결 | `/ws` 업그레이드 `101`, 남의 오리진(`https://evil.example.com`)은 `403` |
| 회원 흐름 (같은 서버를 `localhost:8088`로) | 가입·로그인 → 서재 담기 → 대화방 만들기·메시지 전송(실시간) → 3D 내 서재에 책 표시 |
| 재독 가이드 | Gemini 키를 넣고 백엔드만 다시 만든 뒤 완독한 책으로 생성 `200`(약 3초) |

- 가입이 필요한 확인은 같은 서버를 이 PC 주소로 열어 확인용 계정(`@qa.test`)으로 했습니다. 공개 주소도 같은 nginx·서버로 이어지므로 결과는 같습니다.
- 배포 DB에 확인용 계정 3개, 「데미안」 1권, 대화방 1개가 남아 있습니다.

## 7. 두 PC의 배포는 따로입니다

- sihyeon 노트북과 hyunbin PC에 같은 구성이 **각각** 떠 있을 수 있습니다. DB가 서로 달라 계정·글·서재가 공유되지 않고, 공개 주소도 따로입니다.
- 시연용 데모 데이터는 sihyeon 쪽 시드(PR #25, `deploy.md` 6장)로 넣습니다. hyunbin PC 배포는 아직 데모 데이터가 없습니다.
- 발표 때 어느 PC의 배포를 쓸지는 (미확정)입니다.

## 변경 이력

- 2026-12-04: 최초 작성(hyunbin PC). WSL2·Docker Desktop 설치부터 공개 주소까지, 가상 머신 플랫폼·재부팅 미룸 문제와 해결, 확인 결과.

# 배포 DB(docker compose의 mysql 컨테이너)에 시연용 데모 데이터(04_demo_seed.sql)를 넣는다.
#
#   pwsh -File dev\db\run_demo_seed.ps1        (PowerShell 7. 저장소 어디서 실행해도 된다)
#
# 하는 일
#   1) 지금 DB를 dev/deploy/backups/booktalk-날짜시각.sql로 백업한다(되돌리기용, 커밋 안 함).
#   2) dev/deploy/.env의 DEMO_PASSWORD(데모 계정 공통 비밀번호)를 읽는다. 없으면 무작위로 만들어 .env에 적는다.
#      비밀번호와 해시는 저장소 파일에 남기지 않는다(.env는 커밋 안 함).
#   3) 비밀번호를 BCrypt 해시로 바꿔 @demo_pw_hash로 넘기고 04_demo_seed.sql을 실행한다.
#      시드는 데모 회원(@demo.booktalk.dev)의 데이터만 지우고 다시 넣으므로 여러 번 실행해도 된다.
# 필요한 것: 실행 중인 compose(mysql 컨테이너), Python + bcrypt 패키지(pip install bcrypt)
# 되돌리기: docker compose cp 백업파일 mysql:/tmp/restore.sql 후 mysql로 실행 (docs/deploy.md 참고)

$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)

$dbDir = $PSScriptRoot
$deployDir = Join-Path (Split-Path $dbDir -Parent) 'deploy'
$compose = Join-Path $deployDir 'docker-compose.yml'
$envFile = Join-Path $deployDir '.env'
$utf8 = [Text.UTF8Encoding]::new($false)

function Invoke-Compose {
    & docker compose -f $compose @args
    if ($LASTEXITCODE -ne 0) { throw "docker compose $args 실패 (exit $LASTEXITCODE)" }
}

if (-not (Test-Path $envFile)) { throw "$envFile 가 없습니다. 배포 구성을 먼저 마치세요(docs/deploy.md)." }

# 1) 백업
$backupDir = Join-Path $deployDir 'backups'
New-Item -ItemType Directory -Force $backupDir | Out-Null
$backup = Join-Path $backupDir ("booktalk-{0}.sql" -f (Get-Date -Format 'yyyyMMdd-HHmmss'))
Invoke-Compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysqldump -uroot --default-character-set=utf8mb4 --single-transaction booktalk > /tmp/backup.sql'
Invoke-Compose cp mysql:/tmp/backup.sql $backup
Invoke-Compose exec -T mysql rm -f /tmp/backup.sql
Write-Host "백업: $backup"

# 2) 데모 비밀번호
$line = Get-Content $envFile -Encoding utf8 | Where-Object { $_ -match '^DEMO_PASSWORD=' } | Select-Object -First 1
$password = if ($line) { $line.Substring('DEMO_PASSWORD='.Length).Trim() } else { '' }
if (-not $password) {
    $chars = 'abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789'.ToCharArray()
    $password = -join (1..14 | ForEach-Object { $chars[[Security.Cryptography.RandomNumberGenerator]::GetInt32($chars.Length)] })
    Add-Content $envFile "`n# 시연용 데모 계정(@demo.booktalk.dev) 공통 비밀번호 (dev/db/run_demo_seed.ps1이 만듦)`nDEMO_PASSWORD=$password" -Encoding utf8
    Write-Host "DEMO_PASSWORD를 새로 만들어 $envFile 에 적었습니다."
}

# 3) 해시 + 시드 실행. 해시는 $2a$10$ (Spring BCryptPasswordEncoder 기본값과 같은 형식)
$hash = $password | python -X utf8 -c "import bcrypt,sys; print(bcrypt.hashpw(sys.stdin.read().strip().encode(), bcrypt.gensalt(10, prefix=b'2a')).decode())"
if ($LASTEXITCODE -ne 0 -or $hash -notmatch '^\$2a\$10\$') { throw 'BCrypt 해시를 만들지 못했습니다. pip install bcrypt 후 다시 실행하세요.' }

$tmp = Join-Path ([IO.Path]::GetTempPath()) 'booktalk_demo_seed.sql'
$seed = [IO.File]::ReadAllText((Join-Path $dbDir '04_demo_seed.sql'), $utf8)
[IO.File]::WriteAllText($tmp, "SET @demo_pw_hash = '$hash';`n" + $seed, $utf8)
try {
    Invoke-Compose cp $tmp mysql:/tmp/demo_seed.sql
    Invoke-Compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql -uroot --default-character-set=utf8mb4 -t booktalk < /tmp/demo_seed.sql; s=$?; rm -f /tmp/demo_seed.sql; exit $s'
} finally {
    Remove-Item $tmp -ErrorAction SilentlyContinue
}
Write-Host '데모 데이터를 넣었습니다. 로그인: <닉네임 계정>@demo.booktalk.dev / 비밀번호는 dev/deploy/.env의 DEMO_PASSWORD'

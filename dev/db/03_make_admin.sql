-- 가입한 회원 한 명을 관리자로 바꿉니다 (관리자 가입 API는 없음, prd.md 3장)
-- 1) 회원가입 API(POST /api/auth/signup)로 관리자로 쓸 계정을 먼저 가입합니다.
-- 2) 아래 이메일을 그 계정의 이메일로 바꿔 실행합니다. 비밀번호·해시는 이 파일에 적지 않습니다.
-- 3) 다시 로그인해야 토큰에 ADMIN 권한이 들어갑니다.

UPDATE member SET role = 'ADMIN', updated_at = NOW(6)
WHERE email = '여기에_관리자_이메일';

SELECT id, email, nickname, role FROM member WHERE role = 'ADMIN';

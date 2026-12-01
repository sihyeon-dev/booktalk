import { useEffect, useState } from 'react'
import { fetchMyProfile } from '../api/members'
import { ActivitySection } from '../components/mypage/ActivitySection'
import { NicknameForm } from '../components/mypage/NicknameForm'
import { PasswordForm } from '../components/mypage/PasswordForm'
import { formatDateTime } from '../components/community/postFormat'
import '../styles/mypage.css'

/**
 * 마이페이지 W-17 (prd.md 4.1, 회원 전용 — router.jsx의 RequireMember).
 * 위: 내 정보 수정(이메일 변경 불가, 닉네임, 비밀번호). 아래: 활동 내역 탭(내가 쓴 글 / 내 댓글 / 참여한 대화방).
 * 활동 내역 탭과 페이지는 주소(?tab=&page=)에 둔다. 글을 보고 뒤로 와도 같은 목록이 열린다.
 */
export function MyPage() {
  const [profile, setProfile] = useState(null)
  const [profileError, setProfileError] = useState(null)

  useEffect(() => {
    const controller = new AbortController()
    fetchMyProfile({ signal: controller.signal })
      .then(setProfile)
      .catch((error) => {
        if (!controller.signal.aborted) setProfileError(error)
      })
    return () => controller.abort()
  }, [])

  return (
    <>
      <div className="page-head">
        <h1 className="bt-h1">마이페이지</h1>
      </div>

      <section className="mypage-section" aria-labelledby="mypage-info-title">
        <h2 className="bt-h2 mypage-section-title" id="mypage-info-title">
          내 정보 수정
        </h2>
        {profileError && (
          <p className="bt-status" role="alert">
            {profileError.message}
          </p>
        )}
        {!profile && !profileError && (
          <p className="bt-status" role="status">
            불러오는 중
          </p>
        )}
        {profile && (
          <div className="mypage-info">
            <div className="bt-panel mypage-panel">
              <h3 className="bt-panel-title">계정</h3>
              <dl className="mypage-account">
                <div>
                  <dt>이메일</dt>
                  <dd>
                    {profile.email}
                    <span className="bt-muted mypage-note">이메일은 바꿀 수 없습니다</span>
                  </dd>
                </div>
                <div>
                  <dt>가입일</dt>
                  <dd>{formatDateTime(profile.createdAt).slice(0, 10)}</dd>
                </div>
              </dl>
              <NicknameForm
                nickname={profile.nickname}
                onChanged={(nickname) => setProfile((p) => ({ ...p, nickname }))}
              />
            </div>
            <PasswordForm />
          </div>
        )}
      </section>

      <ActivitySection />
    </>
  )
}

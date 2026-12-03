import { createPortal } from 'react-dom'
import { useOutletContext } from 'react-router'

/**
 * 화면별 내용을 레이아웃 오른쪽 영역에 넣는다(prd.md 5장).
 * 공통 레이아웃에서는 로그인 영역 아래 부가 정보(홈의 내 서재 바로가기·공지, 대화방의 참여자 목록),
 * 내 서재 레이아웃에서는 책 패널이 된다. 오른쪽 영역은 메인과 함께 스크롤되지 않고, 넘치면 이 부분만 안에서 스크롤된다
 * (로그인 영역은 늘 보임, prd.md 5장). 그래도 되도록 한 화면 분량만 둔다.
 */
export function AsideExtra({ children }) {
  const context = useOutletContext()
  const target = context?.asideEl
  if (!target) return null
  return createPortal(children, target)
}

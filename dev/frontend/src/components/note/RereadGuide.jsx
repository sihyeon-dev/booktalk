import { RotateCw, Sparkles } from 'lucide-react'
import { useEffect, useState } from 'react'
import { generateRereadGuide, getRereadGuide } from '../../api/rereadGuides'
import { ConfirmDialog } from '../ConfirmDialog'
import '../../styles/note.css'

/** "2026-12-01T15:38:00.123456" → "2026.12.01 15:38" */
function formatMadeAt(value) {
  if (!value) return ''
  return `${value.slice(0, 10).replaceAll('-', '.')} ${value.slice(11, 16)}`
}

/** 만들기 실패 안내. 서버가 준 문구(429 횟수 초과·AI 사용량 초과, 502 AI 실패)를 그대로 쓰고, 응답이 없을 때만 따로. */
function failMessage(error) {
  if (error.code === 'NETWORK_ERROR') {
    return '응답을 받지 못했습니다. 잠시 후 다시 시도해 주세요.'
  }
  return error.message
}

/**
 * 재독 가이드(W-16, prd.md 4.6): 책 패널 안. 상태는 생성 전, 생성 중, 실패, 결과.
 * 다시 만들면 저장된 가이드를 덮어쓰므로 확인을 받고, 실패하면 저장된 가이드를 그대로 보여 준다.
 * AI 답은 글자로만 표시한다(HTML로 넣지 않음).
 */
export function RereadGuide({ workId }) {
  const [guide, setGuide] = useState(null)
  // 처음은 loading. 책을 바꾸면 부모가 key로 새로 만들므로 effect 안에서 loading으로 되돌리지 않는다.
  const [status, setStatus] = useState('loading') // loading | loadError | ready
  const [generating, setGenerating] = useState(false)
  const [failure, setFailure] = useState(null)
  const [confirming, setConfirming] = useState(false)

  const [loadKey, setLoadKey] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    getRereadGuide(workId, { signal: controller.signal }).then(
      (data) => {
        setGuide(data)
        setStatus('ready')
      },
      (e) => {
        if (controller.signal.aborted) return
        if (e.status === 404) {
          setGuide(null) // 아직 만들지 않음
          setStatus('ready')
        } else {
          setStatus('loadError')
        }
      },
    )
    return () => controller.abort()
  }, [workId, loadKey])

  function retryLoad() {
    setStatus('loading')
    setLoadKey((k) => k + 1)
  }

  async function generate() {
    if (generating) return
    setConfirming(false)
    setGenerating(true)
    setFailure(null)
    try {
      setGuide(await generateRereadGuide(workId))
    } catch (e) {
      setFailure(failMessage(e))
    } finally {
      setGenerating(false)
    }
  }

  return (
    <div className="shelf-panel-section guide-section">
      <div className="note-section-head">
        <h3 className="bt-label">재독 가이드</h3>
        {guide && !generating && (
          <button type="button" className="bt-btn bt-btn-sm" onClick={() => setConfirming(true)}>
            <RotateCw className="bt-icon" aria-hidden="true" />
            다시 만들기
          </button>
        )}
      </div>

      {status === 'loading' && <p className="bt-muted note-state">불러오는 중</p>}

      {status === 'loadError' && (
        <div className="note-state" role="alert">
          <p className="bt-muted">재독 가이드를 불러오지 못했습니다.</p>
          <button type="button" className="bt-btn bt-btn-sm" onClick={retryLoad}>
            다시 시도
          </button>
        </div>
      )}

      {status === 'ready' && (
        <>
          <div aria-live="polite">
            {generating && (
              <p className="guide-progress">
                <Sparkles className="bt-icon" aria-hidden="true" />
                AI가 재독 가이드를 만들고 있습니다. 몇 초 걸릴 수 있어요.
              </p>
            )}
            {failure && !generating && (
              <div className="note-state guide-failure" role="alert">
                <p>{failure}</p>
                {!guide && (
                  <button type="button" className="bt-btn bt-btn-sm" onClick={generate}>
                    다시 시도
                  </button>
                )}
              </div>
            )}
          </div>

          {!guide && !generating && !failure && (
            <div className="note-state">
              <p className="bt-muted">
                다시 읽을 때 주목할 관점, 읽는 방법, 생각해 볼 질문을 AI가 제안합니다. 이 책의 독서 노트가 있으면
                노트를 바탕으로 만듭니다.
              </p>
              <button type="button" className="bt-btn bt-btn-primary bt-btn-sm" onClick={generate}>
                <Sparkles className="bt-icon" aria-hidden="true" />
                재독 가이드 만들기
              </button>
            </div>
          )}

          {guide && <GuideBody guide={guide} />}

          <p className="guide-notice">
            만들 때 책 정보와 이 책의 내 독서 노트가 Google Gemini로 전송됩니다. 무료 등급이라 Google이 보낸 내용을
            서비스 개선에 쓸 수 있으니 노트에 개인정보를 적지 마세요.
          </p>
        </>
      )}

      {confirming && (
        <ConfirmDialog
          title="재독 가이드를 다시 만들까요?"
          description="지금 가이드는 새로 만든 가이드로 바뀌고 되돌릴 수 없습니다."
          confirmLabel="다시 만들기"
          busy={generating}
          onConfirm={generate}
          onCancel={() => setConfirming(false)}
        />
      )}
    </div>
  )
}

function GuideBody({ guide }) {
  return (
    <div className="guide-body">
      <section className="guide-part">
        <h4 className="guide-heading">이번에 주목할 관점</h4>
        <ol className="guide-perspectives">
          {guide.perspectives.map((p, i) => (
            <li key={i}>
              <strong>{p.title}</strong>
              <p>{p.description}</p>
            </li>
          ))}
        </ol>
      </section>
      <section className="guide-part">
        <h4 className="guide-heading">읽는 방법</h4>
        <p className="guide-text">{guide.howToRead}</p>
      </section>
      <section className="guide-part">
        <h4 className="guide-heading">생각해 볼 질문</h4>
        <ul className="guide-questions">
          {guide.questions.map((q, i) => (
            <li key={i}>{q}</li>
          ))}
        </ul>
      </section>
      <p className="guide-meta">{formatMadeAt(guide.createdAt)}에 만듦</p>
    </div>
  )
}

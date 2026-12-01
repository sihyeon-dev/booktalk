import { remainingToNext, STAGE_VIEW, stageLabel } from './decorView'

/**
 * 성장 단계와 다음 단계까지 남은 권수(prd.md 4.4). 단계는 최고 읽은 권수(decor.maxReadCount)로 정해져 내려가지 않는다.
 * mine이면 "내가 더 읽을 권수", 아니면 남의 서재라 단계만 담담하게 보여 준다.
 */
export function StageProgress({ decor, mine = true }) {
  const view = STAGE_VIEW[decor.stage]
  const left = remainingToNext(decor)
  const percent = decor.nextStage
    ? Math.min(100, Math.round((decor.maxReadCount / decor.nextStage.readCountNeeded) * 100))
    : 100
  return (
    <div className="shelf-stage">
      <div className="shelf-stage-head">
        <span className="bt-badge bt-badge-cloth">{stageLabel(decor.stage)} 단계</span>
        <span className="shelf-stage-desc">{view?.desc}</span>
      </div>
      <p className="shelf-stage-next">
        {left == null
          ? '가장 높은 단계입니다.'
          : mine
            ? `${left}권 더 읽으면 ${stageLabel(decor.nextStage.stage)}으로 커집니다.`
            : `${stageLabel(decor.nextStage.stage)}까지 ${left}권 남았습니다.`}
      </p>
      {decor.nextStage && (
        <div
          className="shelf-stage-bar"
          role="progressbar"
          aria-label={`${stageLabel(decor.nextStage.stage)}까지 진행`}
          aria-valuemin={0}
          aria-valuemax={decor.nextStage.readCountNeeded}
          aria-valuenow={Math.min(decor.maxReadCount, decor.nextStage.readCountNeeded)}
        >
          <i style={{ width: `${percent}%` }} />
        </div>
      )}
    </div>
  )
}

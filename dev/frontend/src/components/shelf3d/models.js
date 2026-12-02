// 3D 모델 교체 지점 (shelf-3d.md 7장 "모델").
// 지금은 모든 가구·책·소품을 코드로 만든 기본 도형으로 그린다. 받아 둔 모델(.glb)을 쓰려면
// 파일을 dev/frontend/public/models/ 에 두고 아래에 주소(예: '/models/desk-small.glb')를 적는다.
// 모델 파일과 질감 이미지는 저장소에 올리지 않는다(사용자가 올리라고 할 때만, 2026-12-02 결정).
// 모델은 기본 도형과 같은 기준(바닥 가운데 원점, 앞면 +z, 미터 단위)으로 맞춰 둔다.

/** 성장 단계 가구. 키는 roomSpec.furnitureSpec의 kind */
export const FURNITURE_MODELS = {
  desk: null,
  deskWide: null,
  smallShelf: null,
  library: null,
}

/** 꾸미기 아이템. 키는 아이템 코드(item.code). 없으면 Items3D의 기본 도형 */
export const ITEM_MODELS = {}

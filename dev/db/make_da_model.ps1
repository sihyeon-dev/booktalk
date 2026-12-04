# 북톡 논리 데이터 모델을 DA#(DATAWARE DA#5 Modeler)에 만들고 .damx로 저장합니다.
# 실행: DA# Modeler를 켜 둔 상태에서  pwsh -File dev/db/make_da_model.ps1
#   - 입력: dev/db/02_erd_for_da.sql (테이블 COMMENT = 엔터티명, 칼럼 COMMENT = 속성명)
#   - 출력: dev/db/booktalk_logical.damx (같은 이름의 모델이 열려 있으면 닫고 새로 만듦)
# DA#의 COM API(Modeler5.Application)를 씁니다. 화면을 클릭하지 않습니다.
param(
  [string]$Ddl = (Join-Path $PSScriptRoot '02_erd_for_da.sql'),
  [string]$Out = (Join-Path $PSScriptRoot 'booktalk_logical.damx'),
  [string]$ModelName = '북톡'
)
$ErrorActionPreference = 'Stop'

# ---------- 1. DDL 읽기 ----------
$sql = Get-Content $Ddl -Raw -Encoding utf8
$tables = [ordered]@{}
foreach ($m in [regex]::Matches($sql, "(?s)CREATE TABLE (\w+) \((.*?)\n\) COMMENT = '([^']*)';")) {
  $cols = New-Object System.Collections.Generic.List[object]
  foreach ($line in $m.Groups[2].Value -split "`n") {
    $l = $line.Trim().TrimEnd(',')
    if (!$l -or $l -match '^PRIMARY KEY') { continue }
    if ($l -notmatch "^(\w+)\s+([A-Z]+)(?:\((\d+)(?:,(\d+))?\))?\s+(NOT NULL|NULL)(?:\s+AUTO_INCREMENT)?(?:\s+DEFAULT\s+('[^']*'|\S+))?\s+COMMENT\s+'([^']*)'") { throw "칼럼 줄을 못 읽음: $l" }
    $cols.Add([pscustomobject]@{ Col=$matches[1]; Type=$matches[2]; Len=$matches[3]; Scale=$matches[4]; NotNull=($matches[5] -eq 'NOT NULL'); Default=$matches[6]; Comment=$matches[7] })
  }
  $tables[$m.Groups[1].Value] = [pscustomobject]@{ Name=$m.Groups[1].Value; Logical=$m.Groups[3].Value; Cols=$cols }
}
$fks = @(foreach ($m in [regex]::Matches($sql, "ALTER TABLE (\w+) ADD CONSTRAINT (\w+) FOREIGN KEY \((\w+)\) REFERENCES (\w+) \(id\)")) {
  [pscustomobject]@{ Child=$m.Groups[1].Value; Name=$m.Groups[2].Value; Col=$m.Groups[3].Value; Parent=$m.Groups[4].Value }
})
"DDL: 테이블 $($tables.Count)개, FK $($fks.Count)개"

# ---------- 2. 관계 이름·카디널리티 (db-design.md 5.2·5.4) ----------
# 비식별 관계만 씁니다(모든 PK가 대리키 id). 자식 쪽 필수 여부는 FK 칼럼의 NOT NULL에서 정합니다.
$relName = @{
  fk_bookshelf_member='서재 소유'; fk_chat_participant_member='참여'; fk_chat_room_creator='개설'; fk_chat_room_owner='방장'
  fk_chat_message_sender='발신'; fk_post_member='작성'; fk_comment_member='작성'; fk_post_like_member='추천'
  fk_bookshelf_like_member='좋아요'; fk_guestbook_writer='방명록 작성'; fk_reading_note_member='기록'; fk_reread_guide_member='가이드 생성'
  fk_notice_admin='공지 작성'; fk_report_reporter='신고'; fk_report_processor='처리'; fk_work_owner='사진 책 주인'
  fk_edition_work='판본'; fk_chat_room_work='작품별 방'; fk_reading_note_work='작품 노트'; fk_reread_guide_work='작품 가이드'; fk_post_work='책추천'
  fk_shelf_book_edition='서재에 담김'; fk_chat_room_edition='카드 표지'; fk_post_edition='책 카드'
  fk_chat_room_tag_room='태그'; fk_chat_participant_room='참여자'; fk_chat_message_room='메시지'; fk_reading_note_room='빠른 메모 출처'
  fk_shelf_book_bookshelf='꽂힌 책'; fk_shelf_item_bookshelf='얻은 아이템'; fk_bookshelf_like_bookshelf='받은 좋아요'; fk_guestbook_bookshelf='받은 방명록'
  fk_reading_history_shelf_book='완독 이력'; fk_shelf_item_item='아이템 정의'; fk_comment_post='댓글'; fk_post_like_post='추천'
}
$parentMandatory = @('fk_edition_work', 'fk_bookshelf_member')  # 부모가 자식을 반드시 가짐: 작품 |{ 판본, 회원 || 서재
$oneToOne = @('fk_bookshelf_member')

# ---------- 3. 주제영역 (db-design.md 5.3) ----------
# own: 이 영역의 엔터티, ctx: 참조하는 다른 영역 엔터티. 올린 엔터티 사이의 관계는 DA#가 모두 그립니다.
# 커뮤니티·운영에는 대화방을 넣지 않습니다(신고 → 대화방은 FK 없는 참조라 메모로 설명).
$areas = [ordered]@{
  '전체'          = @{ own = @($tables.Keys); ctx = @() }
  '회원·책·기록'  = @{ own = @('member','work','edition','reading_note','reread_guide'); ctx = @('chat_room') }
  '대화방'        = @{ own = @('chat_room','chat_room_tag','chat_participant','chat_message'); ctx = @('member','work','edition') }
  '서재'          = @{ own = @('bookshelf','shelf_book','reading_history','item','shelf_item','bookshelf_like','guestbook'); ctx = @('member','edition') }
  '커뮤니티·운영' = @{ own = @('post','comment','post_like','notice','report'); ctx = @('member','work','edition') }
}
# 배치(엔터티 왼쪽 위 좌표). note = 신고 대상 설명 메모 위치
$layout = @{
  '전체' = @{ notice=@(40,40); report=@(340,40); post=@(640,40); comment=@(940,40); post_like=@(1240,40); bookshelf_like=@(1540,40); guestbook=@(1840,40)
             reread_guide=@(40,480); reading_note=@(340,480); member=@(640,480); bookshelf=@(1240,480); shelf_item=@(1540,480); item=@(1840,480)
             work=@(340,860); edition=@(640,860); chat_room=@(940,860); shelf_book=@(1240,860); reading_history=@(1540,860)
             chat_room_tag=@(640,1300); chat_participant=@(940,1300); chat_message=@(1240,1300); note=@(40,1300) }
  '회원·책·기록' = @{ member=@(40,320); reread_guide=@(380,40); work=@(700,40); edition=@(1050,40); reading_note=@(420,700); chat_room=@(1050,480) }
  '대화방' = @{ member=@(400,40); work=@(40,330); chat_room=@(400,330); edition=@(40,640); chat_room_tag=@(300,680); chat_participant=@(560,680); chat_message=@(820,680) }
  '서재' = @{ member=@(400,40); bookshelf_like=@(40,220); guestbook=@(780,220); bookshelf=@(400,320); edition=@(40,640); shelf_book=@(400,640); shelf_item=@(780,640); item=@(1120,640); reading_history=@(400,980) }
  '커뮤니티·운영' = @{ member=@(420,40); report=@(1150,40); work=@(40,230); post=@(420,400); post_like=@(800,400); notice=@(1150,420); edition=@(40,560); comment=@(420,820); note=@(800,720) }
}
$reportNote = "신고(report)의 대상은 FK 없는 논리 참조입니다.`r`ntarget_type(ROOM/POST/COMMENT) + target_id로 대화방·게시글·댓글 중 하나를 가리키며, 존재 검사는 서비스가 맡습니다(db-design.md 5.5)."

# 다이어그램 창을 맨 위·왼쪽으로 스크롤(스크롤된 상태에서 좌표를 넣으면 그만큼 밀려 놓임)
Add-Type @"
using System;using System.Text;using System.Runtime.InteropServices;
public static class DaView {
  delegate bool P(IntPtr h, IntPtr l);
  [DllImport("user32.dll")] static extern bool EnumChildWindows(IntPtr p, P cb, IntPtr l);
  [DllImport("user32.dll")] static extern int GetClassName(IntPtr h, StringBuilder s, int n);
  [DllImport("user32.dll")] static extern bool IsWindowVisible(IntPtr h);
  [DllImport("user32.dll")] static extern IntPtr SendMessage(IntPtr h, int m, IntPtr w, IntPtr l);
  public static void ScrollHome(IntPtr main) {
    EnumChildWindows(main, (h, l) => { var s = new StringBuilder(256); GetClassName(h, s, 256);
      if (IsWindowVisible(h) && s.ToString().StartsWith("AfxFrameOrView")) { SendMessage(h, 0x114, (IntPtr)6, IntPtr.Zero); SendMessage(h, 0x115, (IntPtr)6, IntPtr.Zero); }
      return true; }, IntPtr.Zero);
  }
}
"@
$mainWnd = (Get-Process Modeler5 -ErrorAction Stop | Select-Object -First 1).MainWindowHandle

# ---------- 4. 모델 만들기 ----------
$app = New-Object -ComObject Modeler5.Application
$old = $app.GetModel($ModelName); if ($old) { $app.SetActiveModel($old); $app.CloseActiveModelFile() }
$model = $app.NewModel($ModelName)
$model.Desc = '북톡(BookTalk) 논리 데이터 모델. 기준 문서: dev/docs/db-design.md 4·5장, 원본: dev/db/02_erd_for_da.sql'

$ent = @{}; $fkCols = @{}; foreach ($f in $fks) { $fkCols["$($f.Child).$($f.Col)"] = $true }
foreach ($t in $tables.Values) {
  $e = $model.NewEntity($t.Logical); $e.TableName = $t.Name
  foreach ($c in $t.Cols) {
    if ($fkCols["$($t.Name).$($c.Col)"]) { continue }   # FK 속성은 관계를 걸 때 부모 PK에서 이관됨
    $a = $e.NewAttribute($(if ($c.Col -eq 'id') { "$($t.Logical)ID" } else { $c.Comment }))
    $a.ColName = $c.Col; $a.ColType = $c.Type
    if ($c.Len) { $a.ColLen = $c.Len }; if ($c.Scale) { $a.ColScale = $c.Scale }
    if ($c.Default) { $a.ColDefault = $c.Default.Trim("'") }
    if ($c.Col -eq 'id') { $a.PK = $true }
    $a.NotNull = $c.NotNull
  }
  $ent[$t.Name] = $e
}

$rel = @{}
foreach ($f in $fks) {
  $p = $ent[$f.Parent]; $ch = $ent[$f.Child]
  $col = $tables[$f.Child].Cols | Where-Object { $_.Col -eq $f.Col }
  $r = $model.LinkRelation($p, $ch)
  $pk = $p.GetAttribute("$($tables[$f.Parent].Logical)ID")
  if ($r.GetRoleName($pk) -ne $col.Comment) { $r.SetRoleName($pk, $col.Comment) }   # 역할명 = 칼럼 COMMENT
  $ch.GetAttribute($col.Comment).ColName = $f.Col
  $r.SetLineMandatory(($parentMandatory -contains $f.Name), $col.NotNull)
  if ($oneToOne -contains $f.Name) { $r.SetLineCardinality($false, $false) }
  $r.Name = $relName[$f.Name]
  $rel[$f.Name] = $r
}

foreach ($t in $tables.Values) {   # 속성 순서를 DDL 칼럼 순서와 같게
  $n = 0
  foreach ($c in $t.Cols) {
    $a = $ent[$t.Name].GetAttribute($(if ($c.Col -eq 'id') { "$($t.Logical)ID" } else { $c.Comment }))
    if (!$a) { throw "속성 없음: $($t.Name).$($c.Col)" }
    $ent[$t.Name].SetAttributeOrder($a, $n); $n++
  }
}

# ---------- 5. 주제영역·다이어그램 ----------
$first = $model.Subjects.Item(0); $first.Name = '전체'
foreach ($k in $areas.Keys) {
  $subj = if ($k -eq '전체') { $first } else { $model.NewSubject($k) }
  $pane = $subj.GetLogicalPane(); if (!$pane) { $pane = $subj.MakeLogicalPane() }
  $members = @($areas[$k].own) + @($areas[$k].ctx)
  foreach ($tn in $members) { $pane.AppendObject($ent[$tn]) }
  $app.SetActiveDiagram($pane); Start-Sleep -Milliseconds 500; [DaView]::ScrollHome($mainWnd); Start-Sleep -Milliseconds 300
  foreach ($tn in $members) {
    $ent[$tn].UpdateDrawEntity(); $pane.SizeFitEntity($ent[$tn])
    $x=0;$y=0;$w=0;$h=0; $pane.GetObjectPosition($ent[$tn],[ref]$x,[ref]$y,[ref]$w,[ref]$h)
    $pane.SetObjectPosition($ent[$tn], $layout[$k][$tn][0], $layout[$k][$tn][1], $w, $h)
  }
  $pane.LayoutRelation()
  if ($layout[$k]['note']) { $pane.AppendTextBox($layout[$k]['note'][0], $layout[$k]['note'][1], 430, 80, $reportNote) }
  "  주제영역 $k : 엔터티 $($pane.Entitys.Count), 관계 $($pane.Relations.Count)"
}
$app.SetActiveDiagram($first.GetLogicalPane())
$model.ActionCommit('북톡 논리 모델 생성')
$app.SetActiveModel($model); $app.SaveActiveModelFileAs($Out)
"모델: 엔터티 $($model.Entitys.Count)개, 관계 $($model.Relations.Count)개, 주제영역 $($model.Subjects.Count)개 -> $Out"



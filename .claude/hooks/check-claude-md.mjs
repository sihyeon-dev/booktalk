// CLAUDE.md 안내와 실제 폴더 구조가 어긋났는지 검사한다.
// Stop 훅으로 실행되어, 어긋나면 Claude에게 고치라고 돌려보낸다(.claude/settings.json).
// 직접 실행: node .claude/hooks/check-claude-md.mjs --report
//
// 검사 항목
// 1. dev/·school/ 바로 아래 폴더가 루트 CLAUDE.md와 해당 폴더 CLAUDE.md에 적혀 있는가
// 2. CLAUDE.md에서 "아직 없음·새로 시작 예정"이라고 한 폴더가 실제로는 있는가
// 3. dev/docs/*.md 문서가 dev/CLAUDE.md 문서 라우팅에 있는가
// 4. CLAUDE.md 안의 상대 경로 링크가 실제 파일·폴더를 가리키는가

import { execFileSync } from 'node:child_process'
import { existsSync, readFileSync, readdirSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..', '..')
const reportOnly = process.argv.includes('--report')

function readStdin() {
  if (reportOnly || process.stdin.isTTY) return {}
  try {
    return JSON.parse(readFileSync(0, 'utf8') || '{}')
  } catch {
    return {}
  }
}

function read(rel) {
  const p = join(ROOT, rel)
  return existsSync(p) ? readFileSync(p, 'utf8') : null
}

/** git이 추적하거나 무시되지 않은 파일이 있는 top/<폴더> 목록(node_modules·build 등 무시 대상은 빠짐) */
function subdirsOf(top) {
  let out = ''
  try {
    out = execFileSync(
      'git',
      ['-c', 'core.quotepath=false', 'ls-files', '--cached', '--others', '--exclude-standard', '--', `${top}/`],
      { cwd: ROOT, encoding: 'utf8', maxBuffer: 32 * 1024 * 1024, stdio: ['ignore', 'pipe', 'ignore'] },
    )
  } catch {
    return []
  }
  const dirs = new Set()
  for (const line of out.split('\n')) {
    const parts = line.trim().split('/')
    if (parts.length > 2 && !parts[1].startsWith('.')) dirs.add(parts[1])
  }
  return [...dirs].filter((d) => existsSync(join(ROOT, top, d))).sort()
}

/** git이 무시하는 경로인가(.gitignore). 판단이 안 되면 무시 대상이 아닌 것으로 본다. */
function isGitIgnored(rel) {
  try {
    execFileSync('git', ['check-ignore', '-q', '--', rel.split('\\').join('/')], { cwd: ROOT, stdio: 'ignore' })
    return true
  } catch {
    return false
  }
}

const problems = []
const rootMd = read('CLAUDE.md') ?? ''
const folderMd = { dev: read('dev/CLAUDE.md') ?? '', school: read('school/CLAUDE.md') ?? '' }

// 1. 하위 폴더가 안내에 있는가
for (const top of ['dev', 'school']) {
  for (const d of subdirsOf(top)) {
    const token = `${d}/`
    if (!rootMd.includes(token)) problems.push(`루트 CLAUDE.md 폴더 구조에 \`${top}/${d}/\`가 없습니다.`)
    // school/CLAUDE.md는 git에 올리지 않아(.gitignore) 다른 PC에는 없을 수 있다. 파일이 있을 때만 검사한다.
    if (existsSync(join(ROOT, top, 'CLAUDE.md')) && !folderMd[top].includes(token)) problems.push(`${top}/CLAUDE.md에 \`${d}/\` 폴더 설명이 없습니다.`)
  }
}

// 2. "아직 없음"이라고 한 폴더가 실제로 있는가
const claudeMdFiles = ['CLAUDE.md', 'dev/CLAUDE.md', 'school/CLAUDE.md']
const missingWords = /아직 없음|새로 시작 예정|아직 만들지 않음/
for (const file of claudeMdFiles) {
  const text = read(file)
  if (!text) continue
  const base = file === 'CLAUDE.md' ? '' : dirname(file)
  text.split('\n').forEach((line, i) => {
    const hit = line.match(missingWords)
    if (!hit) return
    // "아직 없음" 바로 앞 구절(마지막 , : ; | 뒤부터)에 나온 폴더만 본다.
    const before = line.slice(0, hit.index)
    const clause = before.slice(Math.max(...[',', ':', ';', '|'].map((s) => before.lastIndexOf(s))) + 1)
    for (const m of clause.matchAll(/([A-Za-z0-9_\-가-힣]+)\/(?=[\s)`·,(]|$)/g)) {
      const name = m[1]
      const candidates = [join(ROOT, base, name), join(ROOT, 'dev', name), join(ROOT, 'school', name)]
      if (candidates.some((p) => existsSync(p))) {
        problems.push(`${file}:${i + 1} \`${name}/\`를 "아직 없음"으로 적었지만 이미 있습니다.`)
      }
    }
  })
}

// 3. dev/docs 문서가 dev/CLAUDE.md 라우팅에 있는가
const docsDir = join(ROOT, 'dev', 'docs')
if (existsSync(docsDir)) {
  for (const f of readdirSync(docsDir).filter((n) => n.endsWith('.md'))) {
    if (!folderMd.dev.includes(f)) problems.push(`dev/CLAUDE.md 문서 라우팅에 \`docs/${f}\`가 없습니다.`)
  }
}

// 4. 상대 경로 링크가 살아 있는가
for (const file of claudeMdFiles) {
  const text = read(file)
  if (!text) continue
  const base = file === 'CLAUDE.md' ? '' : dirname(file)
  for (const m of text.matchAll(/\]\(([^)\s]+)\)/g)) {
    const target = m[1]
    if (/^[a-z]+:/i.test(target) || target.startsWith('#')) continue
    const path = decodeURIComponent(target.split('#')[0])
    // school/의 녹취록·요건 등은 git에 올리지 않아(.gitignore) 다른 PC에는 없다. 무시 대상 경로는 검사하지 않는다.
    if (path && !existsSync(join(ROOT, base, path)) && !isGitIgnored(join(base, path))) {
      problems.push(`${file}의 링크 \`${target}\`가 가리키는 파일이 없습니다.`)
    }
  }
}

if (reportOnly) {
  console.log(problems.length ? problems.join('\n') : 'CLAUDE.md 안내와 폴더 구조가 맞습니다.')
  process.exit(0)
}

const input = readStdin()
// 이미 이 훅 때문에 한 번 이어서 작업했으면 다시 막지 않는다(고칠 수 없는 경우 무한 반복 방지).
if (input.stop_hook_active || problems.length === 0) process.exit(0)

process.stdout.write(
  JSON.stringify({
    decision: 'block',
    reason:
      'CLAUDE.md 안내와 실제 폴더 구조가 어긋났습니다. 끝내기 전에 해당 CLAUDE.md를 지금 상태에 맞게 고치세요' +
      '(사용자에게 보이는 설명은 한국어). 일부러 남긴 차이면 이유를 사용자에게 알리세요.\n- ' +
      problems.join('\n- '),
  }),
)

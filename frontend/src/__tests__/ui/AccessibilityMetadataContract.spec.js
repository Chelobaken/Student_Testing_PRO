import {
  readFileSync,
} from 'node:fs'
import { resolve } from 'node:path'
import {
  describe,
  expect,
  it,
} from 'vitest'

const frontendDir = process.cwd()
const srcDir = resolve(frontendDir, 'src')

function sourceFromFrontend(relativePath) {
  return readFileSync(
    resolve(frontendDir, relativePath),
    'utf8'
  )
}

function sourceFromSrc(relativePath) {
  return readFileSync(
    resolve(srcDir, relativePath),
    'utf8'
  )
}

describe('accessibility and metadata contracts', () => {
  it('uses Russian document language and a non-template base title', () => {
    const html =
      sourceFromFrontend('index.html')

    expect(html).toContain('<html lang="ru">')
    expect(html).toContain('<title>Skill Check PRO</title>')
    expect(html).not.toContain('Vite App')
  })

  it('keeps only App as the production page main landmark', () => {
    const app = sourceFromSrc('App.vue')

    expect(app).toContain('<main')
    expect(app).toContain('tabindex="-1"')

    const workspaceShell = sourceFromSrc(
      'components/layout/WorkspacePageShell.vue'
    )

    expect(workspaceShell).not.toContain('<main')
    expect(workspaceShell).toContain('<section')

    for (const shell of [
      'components/skills/SkillsPageShell.vue',
      'components/articles/ArticlesPageShell.vue',
      'components/results/ResultsPageShell.vue',
      'components/assessments/AssessmentsPageShell.vue',
    ]) {
      const source = sourceFromSrc(shell)

      expect(source).not.toContain('<main')
      expect(source).toContain('WorkspacePageShell')
    }
  })

  it('tracks the popup state in UiActionMenu accessibility attributes', () => {
    const source =
      sourceFromSrc('components/ui/UiActionMenu.vue')

    expect(source).toContain("const menuOpen = ref(false)")
    expect(source).toContain(':aria-expanded="menuOpen ? \'true\' : \'false\'"')
    expect(source).toContain('@show="onShow"')
    expect(source).toContain('@hide="onHide"')
  })
})

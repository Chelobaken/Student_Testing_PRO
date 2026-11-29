// @vitest-environment node

import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

import {
  describe,
  expect,
  it,
} from 'vitest'

function source(path) {
  return readFileSync(
    resolve(process.cwd(), path),
    'utf8'
  )
}

describe('article content typography contract', () => {
  const css = source('src/theme/article-content.css')
  const main = source('src/main.js')
  const tokens = source('src/theme/tokens.css')

  it('loads the article content stylesheet globally', () => {
    expect(main).toContain("import '@/theme/article-content.css'")
  })

  it('provides semantic article content classes', () => {
    for (const className of [
      '.article-content',
      '.article-content__text',
      '.article-content__lead',
      '.article-content__section',
      '.article-content__subsection',
      '.article-content__heading',
      '.article-content__note',
      '.article-content__quote',
      '.article-content__list',
      '.article-content__code',
      '.article-content__figure',
      '.article-content__caption',
      '.article-content__link',
    ]) {
      expect(css).toContain(className)
    }
  })

  it('uses the fixed application font-weight tokens', () => {
    expect(tokens).toContain('--st-font-weight-regular: 400')
    expect(tokens).toContain('--st-font-weight-medium: 500')
    expect(tokens).toContain('--st-font-weight-semibold: 600')
    expect(tokens).toContain('--st-font-weight-bold: 700')

    expect(css).toContain('var(--st-font-weight-regular)')
    expect(css).toContain('var(--st-font-weight-medium)')
    expect(css).toContain('var(--st-font-weight-semibold)')
    expect(css).toContain('var(--st-font-weight-bold)')
  })

  it('keeps code content on the dedicated monospace token', () => {
    expect(css).toContain('font-family: var(--st-font-mono)')
  })

  it('does not introduce a article h1 style', () => {
    expect(css).not.toContain('article-content__h1')
  })
})

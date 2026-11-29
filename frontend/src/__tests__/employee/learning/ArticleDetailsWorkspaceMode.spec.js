import {
  readFileSync,
} from 'node:fs'
import { resolve } from 'node:path'


import {
  describe,
  expect,
  it,
} from 'vitest'

function source(relativePath) {
  return readFileSync(
    resolve(process.cwd(), 'src', relativePath),
    'utf8'
  )
}

describe('article details workspace mode', () => {
  it('uses the effective employee workspace mode for assessment-taking controls', () => {
    const articleDetails = source('views/articles/ArticleDetailsView.vue')

    expect(articleDetails)
      .toContain('authStore.isEmployeeMode')

    expect(articleDetails)
      .not.toContain('authStore.isEmployee ||')
  })
})

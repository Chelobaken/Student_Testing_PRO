import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

import http from '@/api/http'
import { aiApi } from '@/api/ai.api'
import { learningApi } from '@/api/learning.api'
import { articlesApi } from '@/api/articles.api'
import { API_TIMEOUTS } from '@/api/timeouts'
import { responseFileName } from '@/utils/fileDownload'

vi.mock('@/api/http', () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    delete: vi.fn(),
  },
}))

describe('article text export and AI usage api', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    http.get.mockResolvedValue({ data: {} })
    http.post.mockResolvedValue({ data: [] })
  })

  it('downloads article text as blob for mentor and employee', async () => {
    await articlesApi.exportText(3, 'docx')
    await learningApi.exportArticleText(3, 'pdf')

    expect(http.get).toHaveBeenNthCalledWith(1, '/articles/3/text/export', {
      params: { format: 'docx' },
      responseType: 'blob',
      timeout: API_TIMEOUTS.fileTransfer,
    })
    expect(http.get).toHaveBeenNthCalledWith(2, '/public/learning/articles/3/text/export', {
      params: { format: 'pdf' },
      responseType: 'blob',
      timeout: API_TIMEOUTS.fileTransfer,
    })
  })

  it('saves article text into materials', async () => {
    await articlesApi.saveTextAsMaterial(3, 'pdf')

    expect(http.post).toHaveBeenCalledWith('/articles/3/text/materials', null, { params: { format: 'pdf' } })
  })

  it('requests the admin usage report for a period', async () => {
    await aiApi.getUsageReport({ from: '2026-10-01', to: '2026-10-20' })

    expect(http.get).toHaveBeenCalledWith('/admin/ai-usage', {
      params: { from: '2026-10-01', to: '2026-10-20' },
    })
  })

  it('reads and switches AI engines for admins', async () => {
    http.put.mockResolvedValue({ data: [] })

    await aiApi.getEngineSettings()
    await aiApi.setEngine('grading', 'local')

    expect(http.get).toHaveBeenCalledWith('/admin/ai-settings', {})
    expect(http.put).toHaveBeenCalledWith('/admin/ai-settings/grading', { engine: 'local' })
  })

  it('reads utf-8 file names from content-disposition', () => {
    const response = {
      headers: {
        'content-disposition': "attachment; filename=\"article.pdf\"; filename*=UTF-8''%D0%A1%D1%82%D0%B0%D1%82%D1%8C%D1%8F.pdf",
      },
    }

    expect(responseFileName(response, 'x.pdf')).toBe('Статья.pdf')
    expect(responseFileName({ headers: {} }, 'x.pdf')).toBe('x.pdf')
  })
})

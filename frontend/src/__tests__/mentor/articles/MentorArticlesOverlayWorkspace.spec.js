// @vitest-environment node

import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

import {
  describe,
  expect,
  it,
} from 'vitest'

const articles = readFileSync(
  resolve(
    process.cwd(),
    'src',
    'views',
    'mentor',
    'ArticleManagementView.vue'
  ),
  'utf8'
)

const editorDrawer = readFileSync(
  resolve(process.cwd(), 'src', 'components', 'mentor', 'ArticleEditorDrawer.vue'),
  'utf8'
)

const saveFlow = readFileSync(
  resolve(process.cwd(), 'src', 'composables', 'articles', 'useArticleSaveFlow.js'),
  'utf8'
)

const dataFlow = readFileSync(
  resolve(process.cwd(), 'src', 'composables', 'articles', 'useArticleManagementData.js'),
  'utf8'
)


const drawerFlow = readFileSync(
  resolve(process.cwd(), 'src', 'composables', 'articles', 'useArticleDrawerWorkspace.js'),
  'utf8'
)

const deleteFlow = readFileSync(
  resolve(process.cwd(), 'src', 'composables', 'articles', 'useArticleDelete.js'),
  'utf8'
)
const materialFlow = readFileSync(
  resolve(process.cwd(), 'src', 'composables', 'articles', 'useArticleMaterials.js'),
  'utf8'
)

const materialManager = readFileSync(
  resolve(process.cwd(), 'src', 'components', 'mentor', 'ArticleMaterialsManager.vue'),
  'utf8'
)

describe('mentor articles overlay workspace', () => {
  it('keeps the main page focused on browsing and filtering articles', () => {
    expect(articles).toContain('UiFilterBar')
    expect(articles).toContain('useArticleManagementData')
    expect(dataFlow).toContain('filteredArticles')
    expect(dataFlow).toContain('visibilityFilter')
    expect(dataFlow).toContain('assessmentFilter')
    expect(dataFlow).toContain('sortMode')
    expect(dataFlow).toContain('createAbortableRequestGuard')
    expect(articles).toContain('mentor-entity-list')
  })

  it('moves article create and edit work into the shared drawer lifecycle', () => {
    expect(articles).toContain('<ArticleEditorDrawer')
    expect(editorDrawer).toContain('<UiDrawer')
    expect(articles).toContain('useOverlayForm')
    expect(articles).toContain('UiUnsavedChangesConfirm')
    expect(editorDrawer).toContain('mentor-article-form-section')
    expect(articles).toContain('useArticleDrawerWorkspace')
    expect(drawerFlow).toContain('openCreateArticle')
    expect(drawerFlow).toContain('openEditArticle')
    expect(drawerFlow).toContain('requestArticleDrawerClose')
    expect(drawerFlow).toContain('pendingFilesDirty')
    expect(editorDrawer).toContain("emit('save')")
    expect(editorDrawer).toContain("emit('close')")
  })

  it('keeps assessments and materials inside the article editing context', () => {
    expect(articles).toContain('useArticleSaveFlow')
    expect(saveFlow).toContain('syncArticleAssessments')
    expect(saveFlow).toContain('uploadPendingFiles')

    expect(articles).toContain('useArticleMaterials')
    expect(editorDrawer).toContain('<ArticleMaterialsManager')
    expect(materialManager).toContain('<UiFileInput')
    expect(materialFlow).toContain('loadMaterials')
    expect(materialFlow).toContain('downloadMaterial')
    expect(materialFlow).toContain('requestDeleteMaterial')
  })

  it('uses dialogs instead of browser confirmation for destructive actions', () => {
    expect(articles).toContain('useArticleDelete')
    expect(deleteFlow).toContain('deleteConfirmVisible')
    expect(articles).toContain('materialDeleteConfirmVisible')
    expect(articles).toContain('UiDialog')
    expect(articles).not.toContain('window.confirm')
  })

  it('preserves the mentor membership mutation guard and contextual routes', () => {
    expect(deleteFlow).toContain('await ensureSelectedMembershipActive()')
    expect(saveFlow).toContain('await ensureSelectedMembershipActive()')
    expect(articles).toContain("name: 'mentor-topics'")
    expect(articles).toContain("name: 'mentor-questions'")
    expect(articles).toContain("name: 'mentor-assessment-create'")
    expect(articles).toContain('skillMembershipId')
  })
})

// @vitest-environment node

import {
  readFileSync,
} from 'node:fs'
import {
  resolve,
} from 'node:path'

import {
  describe,
  expect,
  it,
} from 'vitest'

const sourcePath = (...segments) =>
  resolve(
    process.cwd(),
    'src',
    ...segments
  )

const assessmentEditor = readFileSync(
  sourcePath(
    'views',
    'mentor',
    'AssessmentEditorView.vue'
  ),
  'utf8'
)

const guardSource = readFileSync(
  sourcePath(
    'composables',
    'shared',
    'useUnsavedNavigationGuard.js'
  ),
  'utf8'
)

const editorStateSource = readFileSync(
  sourcePath(
    'composables',
    'assessments',
    'useAssessmentEditorState.js'
  ),
  'utf8'
)

const saveFlowSource = readFileSync(
  sourcePath(
    'composables',
    'assessments',
    'useAssessmentEditorSaveFlow.js'
  ),
  'utf8'
)

describe('AssessmentEditor unsaved navigation integration', () => {
  it('uses the shared route-level unsaved changes guard', () => {
    expect(assessmentEditor).toContain(
      'useUnsavedNavigationGuard'
    )
    expect(assessmentEditor).toContain(
      'UiUnsavedChangesConfirm'
    )
    expect(assessmentEditor).toContain(
      'navigationConfirmVisible'
    )
    expect(assessmentEditor).toContain(
      '@discard="discardAndNavigate"'
    )
  })

  it('tracks the complete editable assessment state through the shared editor-state composable', () => {
    expect(assessmentEditor).toContain(
      'useAssessmentEditorState'
    )
    expect(editorStateSource).toContain(
      'const editorState = computed'
    )
    expect(editorStateSource).toContain(
      'membershipId:'
    )
    expect(editorStateSource).toContain(
      'teamIds,'
    )
    expect(editorStateSource).toContain(
      'questionCount:'
    )
    expect(editorStateSource).toContain(
      'availableUntil:'
    )
  })

  it('keeps initial form values separate from asynchronously loaded context', () => {
    expect(assessmentEditor).toContain(
      'markInitialContextClean'
    )
    expect(editorStateSource).toContain(
      'nextBaseline.form ='
    )
    expect(editorStateSource).toContain(
      'editorBaseline.value.form'
    )
  })

  it('marks the editor clean only after a fully successful create flow', () => {
    expect(assessmentEditor).toContain(
      'useAssessmentEditorSaveFlow'
    )

    const successMessageIndex =
      saveFlowSource.indexOf(
        'создан и назначен выбранным командам.'
      )
    const cleanIndex =
      saveFlowSource.indexOf(
        'markEditorClean()',
        successMessageIndex
      )
    const catchIndex =
      saveFlowSource.indexOf(
        '} catch (error)',
        successMessageIndex
      )

    expect(successMessageIndex).toBeGreaterThan(-1)
    expect(cleanIndex).toBeGreaterThan(successMessageIndex)
    expect(cleanIndex).toBeLessThan(catchIndex)
  })

  it('keeps browser unload handling inside the shared composable', () => {
    expect(guardSource).toContain(
      "window.addEventListener(\n      'beforeunload'"
    )
    expect(guardSource).toContain(
      'event.preventDefault()'
    )
    expect(assessmentEditor).not.toContain(
      "addEventListener('beforeunload'"
    )
  })
})

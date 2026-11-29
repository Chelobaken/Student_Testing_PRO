import {
  describe,
  expect,
  it,
} from 'vitest'

import {
  buildCourseTemplateListParams,
  canCreateCourseTemplate,
} from '@/utils/courseTemplateContext'

import componentSource from '@/views/mentor/CourseTemplatesView.vue?raw'
import dataSource from '@/composables/course-templates/useCourseTemplatesData.js?raw'

describe('course template admin context', () => {
  it('filters admin templates by the mentor from the selected membership', () => {
    expect(
      buildCourseTemplateListParams({
        skillId: 7,
        isAdmin: true,
        currentPersonId: 999,
        selectedMembership: {
          id: 31,
          skillId: 7,
          personId: 42,
        },
      })
    ).toEqual({
      skillId: 7,
      authorPersonId: 42,
    })
  })

  it('keeps a normal mentor scoped to the current person', () => {
    expect(
      buildCourseTemplateListParams({
        skillId: '7',
        isAdmin: false,
        currentPersonId: '15',
        selectedMembership: {
          id: 22,
          skillId: 7,
          personId: 15,
        },
      })
    ).toEqual({
      skillId: 7,
      authorPersonId: 15,
    })
  })

  it('does not allow frontend creation of a mentor-owned template by admin', () => {
    expect(
      canCreateCourseTemplate({
        isAdmin: true,
      })
    ).toBe(false)

    expect(
      canCreateCourseTemplate({
        isAdmin: false,
      })
    ).toBe(true)
  })
  it('keeps actor scoping inside the shared data loader without client-controlled actor fields', () => {
    const productionSource = `${componentSource}\n${dataSource}`

    expect(componentSource)
      .toContain('useCourseTemplatesData')

    expect(dataSource)
      .toContain('buildCourseTemplateListParams')

    expect(productionSource)
      .not.toContain('createdByPersonId')

    expect(productionSource)
      .not.toContain('publishedByPersonId')

    expect(productionSource)
      .not.toContain('authorPersonId:')
  })

})

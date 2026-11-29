import {
  describe,
  expect,
  it,
} from 'vitest'

import {
  useResultsFilters,
} from '@/composables/results/useResultsFilters'

describe('useResultsFilters', () => {
  it('keeps cascade state isolated for each ResultsView instance', () => {
    const first = useResultsFilters()
    const second = useResultsFilters()

    first.skillId.value = 17
    first.skills.value = [{ id: 17, name: 'Математика' }]
    first.assessmentId.value = 31

    expect(second.skillId.value).toBe('')
    expect(second.skills.value).toEqual([])
    expect(second.assessmentId.value).toBe('')
  })

  it('clears every downstream mentor selection when its parent changes', () => {
    const filters = useResultsFilters()
    filters.skillId.value = 17
    filters.skills.value = [{ id: 17, name: 'Математика' }]
    filters.articleId.value = 23
    filters.assessmentId.value = 31
    filters.teamId.value = 47
    filters.employeeId.value = 59
    filters.articles.value = [{ id: 23 }]
    filters.assessments.value = [{ id: 31 }]
    filters.teams.value = [{ id: 47 }]
    filters.employees.value = [{ id: 59 }]

    filters.resetAfterSkill()

    expect(filters.skillId.value).toBe(17)
    expect(filters.skills.value).toEqual([{ id: 17, name: 'Математика' }])
    expect([
      filters.articleId.value,
      filters.assessmentId.value,
      filters.teamId.value,
      filters.employeeId.value,
    ]).toEqual(['', '', '', ''])
    expect([
      filters.articles.value,
      filters.assessments.value,
      filters.teams.value,
      filters.employees.value,
    ]).toEqual([[], [], [], []])
  })

  it('resets only descendants of article, assessment and team', () => {
    const filters = useResultsFilters()
    filters.skillId.value = 17
    filters.articleId.value = 23
    filters.assessmentId.value = 31
    filters.teamId.value = 47
    filters.employeeId.value = 59
    filters.articles.value = [{ id: 23 }]
    filters.assessments.value = [{ id: 31 }]
    filters.teams.value = [{ id: 47 }]
    filters.employees.value = [{ id: 59 }]

    filters.resetAfterTeam()
    expect(filters.teamId.value).toBe(47)
    expect(filters.employeeId.value).toBe('')
    expect(filters.employees.value).toEqual([])

    filters.employeeId.value = 59
    filters.resetAfterAssessment()
    expect(filters.assessmentId.value).toBe(31)
    expect(filters.teamId.value).toBe('')
    expect(filters.employeeId.value).toBe('')
    expect(filters.teams.value).toEqual([])

    filters.teamId.value = 47
    filters.assessmentId.value = 31
    filters.resetAfterArticle()
    expect(filters.articleId.value).toBe(23)
    expect(filters.assessmentId.value).toBe('')
    expect(filters.teamId.value).toBe('')
    expect(filters.assessments.value).toEqual([])
    expect(filters.skillId.value).toBe(17)
    expect(filters.articles.value).toEqual([{ id: 23 }])
  })

  it('derives mentor params from selected values but never adds mentor-only filters for employee', () => {
    const filters = useResultsFilters()
    expect(filters.mentorParams()).toEqual({})
    expect(filters.employeeParams()).toEqual({})

    filters.skillId.value = 17
    filters.articleId.value = 23
    filters.assessmentId.value = 31
    filters.teamId.value = 47
    filters.employeeId.value = 59

    expect(filters.mentorParams()).toEqual({
      skillId: 17,
      articleId: 23,
      assessmentId: 31,
      teamId: 47,
      employeeId: 59,
    })
    expect(filters.employeeParams()).toEqual({ skillId: 17, assessmentId: 31 })
  })

  it('derives employee assessment options only from that employee result context', () => {
    const filters = useResultsFilters()
    filters.skillId.value = 17

    filters.setEmployeeAssessmentOptions({
      attempts: [
        { assessmentId: 31, assessmentName: 'Язык' },
        { assessmentId: 31, assessmentName: 'Другая попытка' },
        { assessmentId: 42, assessmentName: 'Алгебра' },
        { assessmentId: 0, assessmentName: 'Недопустимый ID' },
        { assessmentId: 'not-a-number', assessmentName: 'Недопустимый ID' },
      ],
    })
    expect(filters.assessments.value).toEqual([
      { id: 42, title: 'Алгебра' },
      { id: 31, title: 'Язык' },
    ])

    filters.assessmentId.value = 31
    expect(filters.selectedEmployeeAssessmentIsValid()).toBe(true)
    filters.assessmentId.value = 999
    expect(filters.selectedEmployeeAssessmentIsValid()).toBe(false)
    filters.resetInvalidEmployeeAssessment()
    expect(filters.assessmentId.value).toBe('')
    expect(filters.selectedEmployeeAssessmentIsValid()).toBe(true)

    filters.assessmentId.value = 42
    filters.resetEmployeeSkill()
    expect(filters.skillId.value).toBe(17)
    expect(filters.assessmentId.value).toBe('')
    expect(filters.assessments.value).toEqual([])
  })
})

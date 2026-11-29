import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'
import {
  defineComponent,
  h,
  ref,
} from 'vue'
import {
  flushPromises,
  mount,
} from '@vue/test-utils'

const state = vi.hoisted(() => ({
  route: {
    query: {},
  },
  mentor: {},
  api: {
    articlesAll: vi.fn(),
    articleAssessments: vi.fn(),
    create: vi.fn(),
    update: vi.fn(),
    setAssessments: vi.fn(),
    getMaterials: vi.fn(),
    uploadMaterials: vi.fn(),
    assessmentsAll: vi.fn(),
  },
}))

vi.mock('vue-router', () => ({
  useRoute: () => state.route,
  matchedRouteKey: Symbol('matchedRouteKey'),
  onBeforeRouteLeave: () => {},
}))

vi.mock('@/composables/mentor/useMentorSkills', () => ({
  useMentorSkills: () => state.mentor,
}))

// Версии курса не участвуют в сценарии повторного сохранения — у навыка их нет.
vi.mock('@/stores/auth', () => ({
  useAuthStore: () => ({ isAdminMode: false, personId: 7 }),
}))

vi.mock('@/api', () => ({
  getApiErrorMessage: (_error, fallback) => fallback,
  articlesApi: {
    getAll: state.api.articlesAll,
    getAssessments: state.api.articleAssessments,
    create: state.api.create,
    update: state.api.update,
    setAssessments: state.api.setAssessments,
    getMaterials: state.api.getMaterials,
    uploadMaterials: state.api.uploadMaterials,
  },
  assessmentsApi: {
    getAll: state.api.assessmentsAll,
  },
  coursesApi: {
    getTemplates: () => Promise.resolve({ data: [] }),
    getVersions: () => Promise.resolve({ data: [] }),
  },
}))

import ArticleManagementView from '@/views/mentor/ArticleManagementView.vue'

const Passthrough = defineComponent({
  setup(_, { slots }) {
    return () => h('section', [
      slots.default?.(),
      slots.filters?.(),
      slots.actions?.(),
      slots.footer?.(),
    ])
  },
})

const UiButtonStub = defineComponent({
  name: 'UiButton',
  inheritAttrs: false,
  props: {
    label: { type: String, default: '' },
    disabled: { type: Boolean, default: false },
    loading: { type: Boolean, default: false },
  },
  emits: ['click'],
  setup(props, { attrs, slots, emit }) {
    return () => h(
      'button',
      {
        ...attrs,
        disabled: props.disabled || props.loading,
        onClick: (event) => emit('click', event),
      },
      props.label || slots.default?.()
    )
  },
})

const UiInputStub = defineComponent({
  name: 'UiInput',
  inheritAttrs: false,
  props: {
    modelValue: { type: String, default: '' },
    label: { type: String, default: '' },
  },
  emits: ['update:modelValue'],
  setup(props, { attrs, emit }) {
    return () => h('label', [
      h('span', props.label),
      h('input', {
        ...attrs,
        value: props.modelValue,
        onInput: (event) => emit('update:modelValue', event.target.value),
      }),
    ])
  },
})

const UiTextareaStub = defineComponent({
  name: 'UiTextarea',
  props: {
    modelValue: { type: String, default: '' },
  },
  emits: ['update:modelValue'],
  setup(props, { emit }) {
    return () => h('textarea', {
      value: props.modelValue,
      onInput: (event) => emit('update:modelValue', event.target.value),
    })
  },
})

const UiDrawerStub = defineComponent({
  name: 'UiDrawer',
  props: {
    modelValue: { type: Boolean, default: false },
    title: { type: String, default: '' },
  },
  setup(props, { slots }) {
    return () => props.modelValue
      ? h('aside', [
          h('h2', props.title),
          slots.default?.(),
          slots.footer?.(),
        ])
      : null
  },
})

const UiFileInputStub = defineComponent({
  name: 'UiFileInput',
  emits: ['files-change'],
  setup() {
    return () => h('input', { type: 'file' })
  },
})

const UiAlertStub = defineComponent({
  name: 'UiAlert',
  props: {
    message: { type: String, default: '' },
  },
  setup(props) {
    return () => h('div', props.message)
  },
})

function buttonByText(wrapper, text) {
  return wrapper
    .findAll('button')
    .find((button) => button.text().includes(text))
}

function mountView() {
  return mount(ArticleManagementView, {
    global: {
      stubs: {
        MentorPageShell: Passthrough,
        UiAlert: UiAlertStub,
        UiButton: UiButtonStub,
        UiCard: Passthrough,
        UiCheckbox: Passthrough,
        UiDialog: false,
        UiDrawer: UiDrawerStub,
        UiEmptyState: Passthrough,
        UiFileInput: UiFileInputStub,
        UiFilterBar: Passthrough,
        UiInput: UiInputStub,
        UiSelect: Passthrough,
        UiTextarea: UiTextareaStub,
        UiUnsavedChangesConfirm: false,
      },
    },
  })
}

describe('article partial-create retry', () => {
  beforeEach(() => {
    state.route.query = {}

    state.mentor = {
      loadingSkills: ref(false),
      selectedMembershipId: ref(10),
      selectedSkillId: ref(20),
      selectedSkill: ref({ id: 20, name: 'Базы данных' }),
      selectedMembership: ref({ id: 10, skillId: 20 }),
      membershipOptions: ref([{ value: 10, label: 'Базы данных' }]),
      ensureSelectedMembershipActive: vi.fn().mockResolvedValue(undefined),
      loadMentorSkills: vi.fn().mockResolvedValue(undefined),
    }

    state.api.articlesAll.mockReset()
    state.api.articlesAll.mockResolvedValue({ data: [] })
    state.api.articleAssessments.mockReset()
    state.api.articleAssessments.mockResolvedValue({ data: [] })
    state.api.assessmentsAll.mockReset()
    state.api.assessmentsAll.mockResolvedValue({ data: [] })
    state.api.getMaterials.mockReset()
    state.api.getMaterials.mockResolvedValue({ data: [] })
    state.api.uploadMaterials.mockReset()
    state.api.uploadMaterials.mockResolvedValue({ data: [] })
    state.api.update.mockReset()
    state.api.update.mockImplementation((id, payload) => Promise.resolve({
      data: { id, ...payload },
    }))
    state.api.create.mockReset()
    state.api.create.mockImplementation((payload) => Promise.resolve({
      data: { id: 100, ...payload },
    }))
    state.api.setAssessments.mockReset()
    state.api.setAssessments
      .mockRejectedValueOnce(new Error('linked assessments unavailable'))
      .mockResolvedValue({ data: [] })
  })

  it('does not POST a second article when dependent saving fails and Save is retried', async () => {
    const wrapper = mountView()
    await flushPromises()

    await buttonByText(wrapper, 'Добавить статью').trigger('click')
    await wrapper.find('input').setValue('Статья 1')

    await buttonByText(wrapper, 'Создать статью').trigger('click')
    await flushPromises()

    expect(state.api.create).toHaveBeenCalledTimes(1)
    expect(state.api.update).not.toHaveBeenCalled()
    expect(state.api.setAssessments).toHaveBeenCalledTimes(1)
    expect(wrapper.text()).toContain('Статья 1')
    expect(wrapper.text()).toContain('Статья уже создана')

    await buttonByText(wrapper, 'Сохранить статью').trigger('click')
    await flushPromises()

    expect(state.api.create).toHaveBeenCalledTimes(1)
    expect(state.api.update).not.toHaveBeenCalled()
    expect(state.api.setAssessments).toHaveBeenCalledTimes(2)
    expect(wrapper.text()).toContain('Статья создана.')
  })

  it('retries a failed material upload without creating the article again', async () => {
    state.api.setAssessments.mockReset()
    state.api.setAssessments.mockResolvedValue({ data: [] })
    state.api.uploadMaterials
      .mockRejectedValueOnce(new Error('storage unavailable'))
      .mockResolvedValue({ data: [] })

    const wrapper = mountView()
    await flushPromises()

    await buttonByText(wrapper, 'Добавить статью').trigger('click')
    await wrapper.find('input:not([type="file"])').setValue('Статья с файлом')
    wrapper.findComponent(UiFileInputStub).vm.$emit('files-change', [
      { name: 'notes.pdf' },
    ])
    await flushPromises()

    await buttonByText(wrapper, 'Создать статью').trigger('click')
    await flushPromises()

    expect(state.api.create).toHaveBeenCalledTimes(1)
    expect(state.api.uploadMaterials).toHaveBeenCalledTimes(1)
    expect(wrapper.text()).toContain('Статья уже создана')
    expect(wrapper.text()).toContain('notes.pdf')

    await buttonByText(wrapper, 'Сохранить статью').trigger('click')
    await flushPromises()

    expect(state.api.create).toHaveBeenCalledTimes(1)
    expect(state.api.update).not.toHaveBeenCalled()
    expect(state.api.uploadMaterials).toHaveBeenCalledTimes(2)
    expect(wrapper.text()).toContain('Статья создана.')
  })

})

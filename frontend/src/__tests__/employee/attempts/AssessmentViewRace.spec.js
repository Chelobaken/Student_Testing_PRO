import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

import {
  flushPromises,
  shallowMount,
} from '@vue/test-utils'

import {
  defineComponent,
  nextTick,
} from 'vue'

const routerState = vi.hoisted(() => ({
  routeSeed: {
    params: {
      assessmentId: '12',
    },
    query: {
      assignmentId: '34',
    },
  },
  route: null,
  back: vi.fn(),
  leaveHandler: null,
}))

vi.mock('vue-router', async () => {
  const {
    reactive,
  } = await vi.importActual('vue')

  routerState.route = reactive(
    routerState.routeSeed
  )

  return {
    useRoute: () => routerState.route,
    useRouter: () => ({
      back: routerState.back,
    }),
    onBeforeRouteLeave: (handler) => {
      routerState.leaveHandler = handler
    },
  }
})

vi.mock('@/api', () => ({
  getApiErrorMessage: (
    error,
    fallback
  ) => error?.message || fallback,
  learningApi: {
    startAttempt: vi.fn(),
    submitAttempt: vi.fn(),
  },
}))

import { learningApi } from '@/api'
import AssessmentView from '@/views/assessments/AssessmentView.vue'

const AssessmentsPageShellStub = defineComponent({
  name: 'AssessmentsPageShell',
  props: {
    title: {
      type: String,
      required: true,
    },
    subtitle: {
      type: String,
      default: '',
    },
  },
  template: `
    <main data-testid="assessments-page-shell">
      <h1 data-testid="page-title">{{ title }}</h1>
      <div data-testid="page-actions">
        <slot name="actions" />
      </div>
      <div data-testid="page-content">
        <slot />
      </div>
    </main>
  `,
})

const UiButtonStub = defineComponent({
  name: 'UiButton',
  props: {
    disabled: {
      type: Boolean,
      default: false,
    },
    loading: {
      type: Boolean,
      default: false,
    },
  },
  emits: ['click'],
  template: `
    <button
      type="button"
      :disabled="disabled || loading"
      @click="$emit('click', $event)"
    >
      <slot />
    </button>
  `,
})

const UiAlertStub = defineComponent({
  name: 'UiAlert',
  props: {
    message: {
      type: String,
      default: '',
    },
  },
  template: `
    <div data-testid="alert">{{ message }}</div>
  `,
})


const UiCardStub = defineComponent({
  name: 'UiCard',
  template: `
    <section data-testid="ui-card">
      <slot />
    </section>
  `,
})

const UiInputStub = defineComponent({
  name: 'UiInput',
  props: {
    modelValue: {
      type: [String, Number],
      default: '',
    },
  },
  emits: ['update:modelValue'],
  template: `
    <input
      data-testid="text-answer"
      :value="modelValue"
      @input="$emit('update:modelValue', $event.target.value)"
    />
  `,
})

const mountedWrappers = []

function mountAssessmentView() {
  const wrapper = shallowMount(AssessmentView, {
    global: {
      stubs: {
        AssessmentsPageShell: AssessmentsPageShellStub,
        UiButton: UiButtonStub,
        UiAlert: UiAlertStub,
        UiCard: UiCardStub,
        UiInput: UiInputStub,
      },
    },
  })

  mountedWrappers.push(wrapper)
  return wrapper
}

afterEach(() => {
  mountedWrappers.splice(0).forEach((wrapper) => {
    wrapper.unmount()
  })
})

function deferred() {
  let resolve
  let reject

  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })

  return {
    promise,
    resolve,
    reject,
  }
}

function startResponse({
  assessmentId,
  assignmentId,
  attemptId,
  title,
}) {
  return {
    data: {
      attemptId,
      assignmentId,
      assessment: {
        id: assessmentId,
        assignmentId,
        title,
        attemptsAllowed: 3,
      },
      questions: [
        {
          id: attemptId * 10,
          type: 4,
          text: `${title}: вопрос`,
          points: 1,
        },
      ],
    },
  }
}

function setRoute(
  assessmentId,
  assignmentId
) {
  routerState.route.params.assessmentId =
    String(assessmentId)
  routerState.route.query.assignmentId =
    String(assignmentId)
}

async function settleView() {
  await flushPromises()
  await nextTick()
  await flushPromises()
}

async function answerCurrentQuestion(wrapper) {
  const input = wrapper.find('[data-testid="text-answer"]')

  if (input.exists()) {
    await input.setValue('Ответ для отправки')
  }
}

function submitButton(wrapper) {
  const button = wrapper
    .findAll('button')
    .find((candidate) => (
      candidate.text().includes(
        'Завершить ассессмент'
      )
    ))

  if (!button) {
    throw new Error(
      'Submit button was not rendered by AssessmentView.'
    )
  }

  return button
}

describe('AssessmentView request context integrity', () => {
  beforeEach(() => {
    sessionStorage.clear()
    vi.clearAllMocks()
    routerState.leaveHandler = null

    setRoute(12, 34)

    learningApi.submitAttempt.mockResolvedValue({
      data: {
        correctCount: 0,
        totalCount: 1,
        score: 0,
        details: [],
      },
    })
  })

  it('does not let an older startAttempt response overwrite a newer route', async () => {
    const first = deferred()
    const second = deferred()

    learningApi.startAttempt
      .mockImplementationOnce(
        () => first.promise
      )
      .mockImplementationOnce(
        () => second.promise
      )

    const wrapper =
      mountAssessmentView()

    await nextTick()

    expect(
      learningApi.startAttempt
    ).toHaveBeenCalledWith(34)

    setRoute(13, 35)
    await nextTick()

    expect(
      learningApi.startAttempt
    ).toHaveBeenCalledWith(35)

    second.resolve(
      startResponse({
        assessmentId: 13,
        assignmentId: 35,
        attemptId: 200,
        title: 'Новый ассессмент',
      })
    )

    await flushPromises()

    first.resolve(
      startResponse({
        assessmentId: 12,
        assignmentId: 34,
        attemptId: 100,
        title: 'Старый ассессмент',
      })
    )

    await flushPromises()

    expect(
      wrapper
        .get('[data-testid="page-title"]')
        .text()
    ).toBe('Новый ассессмент')

    await answerCurrentQuestion(wrapper)
    await submitButton(wrapper)
      .trigger('click')

    await flushPromises()

    expect(
      learningApi.submitAttempt
    ).toHaveBeenCalledTimes(1)

    expect(
      learningApi.submitAttempt
    ).toHaveBeenCalledWith(
      200,
      expect.any(Object)
    )
  })

  it('ignores a submit response after the route changes to another assessment', async () => {
    const submit = deferred()
    const secondLoad = deferred()

    learningApi.startAttempt
      .mockResolvedValueOnce(
        startResponse({
          assessmentId: 12,
          assignmentId: 34,
          attemptId: 400,
          title: 'Первый ассессмент',
        })
      )
      .mockImplementationOnce(
        () => secondLoad.promise
      )

    learningApi.submitAttempt
      .mockImplementationOnce(
        () => submit.promise
      )

    const wrapper =
      mountAssessmentView()

    await flushPromises()

    await answerCurrentQuestion(wrapper)
    await submitButton(wrapper)
      .trigger('click')

    await nextTick()

    expect(
      learningApi.submitAttempt
    ).toHaveBeenCalledWith(
      400,
      expect.any(Object)
    )

    setRoute(13, 35)
    await nextTick()

    expect(
      learningApi.startAttempt
    ).toHaveBeenCalledWith(35)

    expect(
      learningApi.startAttempt
    ).toHaveBeenCalledTimes(2)

    secondLoad.resolve(
      startResponse({
        assessmentId: 13,
        assignmentId: 35,
        attemptId: 500,
        title: 'Второй ассессмент',
      })
    )

    await flushPromises()

    expect(
      wrapper
        .get('[data-testid="page-title"]')
        .text()
    ).toBe('Второй ассессмент')

    submit.resolve({
      data: {
        correctCount: 1,
        totalCount: 1,
        score: 1,
        details: [],
      },
    })

    await flushPromises()

    expect(
      wrapper
        .get('[data-testid="page-title"]')
        .text()
    ).toBe('Второй ассессмент')

    expect(
      wrapper.find('[data-testid="alert"]').exists()
    ).toBe(false)
  })

  it('blocks an attempt when backend returns another assignment context', async () => {
    learningApi.startAttempt.mockResolvedValue(
      startResponse({
        assessmentId: 12,
        assignmentId: 99,
        attemptId: 300,
        title: 'Чужой контекст',
      })
    )

    const wrapper =
      mountAssessmentView()

    await settleView()

    const alert =
      wrapper.get('[data-testid="alert"]')

    expect(alert.text()).toContain(
      'не соответствует открытому ассессменту'
    )

    expect(
      submitButton(wrapper).attributes('disabled')
    ).toBeDefined()

    expect(
      learningApi.submitAttempt
    ).not.toHaveBeenCalled()
  })

  it('blocks an attempt when backend returns another assessment for the route', async () => {
    learningApi.startAttempt.mockResolvedValue(
      startResponse({
        assessmentId: 99,
        assignmentId: 34,
        attemptId: 301,
        title: 'Другой ассессмент',
      })
    )

    const wrapper =
      mountAssessmentView()

    await settleView()

    const alert =
      wrapper.get('[data-testid="alert"]')

    expect(alert.text()).toContain(
      'не соответствует открытому ассессменту'
    )

    expect(
      submitButton(wrapper).attributes('disabled')
    ).toBeDefined()

    expect(
      learningApi.submitAttempt
    ).not.toHaveBeenCalled()
  })

  it('blocks a blind second submit when the first request outcome is unknown', async () => {
    learningApi.startAttempt.mockResolvedValue(
      startResponse({
        assessmentId: 12,
        assignmentId: 34,
        attemptId: 601,
        title: 'Ассессмент с долгой отправкой',
      })
    )

    learningApi.submitAttempt.mockRejectedValue({
      code: 'ECONNABORTED',
      isAxiosError: true,
      config: {
        url: '/submit',
      },
    })

    const wrapper =
      mountAssessmentView()

    await flushPromises()

    await answerCurrentQuestion(wrapper)
    await submitButton(wrapper)
      .trigger('click')

    await flushPromises()

    expect(
      learningApi.submitAttempt
    ).toHaveBeenCalledTimes(1)

    const alert =
      wrapper.get('[data-testid="alert"]')

    expect(alert.text()).toContain(
      'повторная отправка заблокирована'
    )

    expect(
      submitButton(wrapper).attributes('disabled')
    ).toBeDefined()

    await answerCurrentQuestion(wrapper)
    await submitButton(wrapper)
      .trigger('click')

    await flushPromises()

    expect(
      learningApi.submitAttempt
    ).toHaveBeenCalledTimes(1)
  })
})

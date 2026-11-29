import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'
import {
  mount,
} from '@vue/test-utils'

let currentRoute

vi.mock('vue-router', () => ({
  useRoute: () => currentRoute,
}))

import AppBreadcrumb from '@/components/layout/AppBreadcrumb.vue'

import {
  BREADCRUMB_CONTEXT_KEY,
  createBreadcrumbContextStore,
} from '@/navigation'

function mountBreadcrumb(breadcrumbContext = null) {
  return mount(AppBreadcrumb, {
    global: {
      ...(breadcrumbContext
        ? {
            provide: {
              [BREADCRUMB_CONTEXT_KEY]:
                breadcrumbContext,
            },
          }
        : {}),
      stubs: {
        RouterLink: {
          name: 'RouterLink',
          props: {
            to: {
              type: [String, Object],
              required: true,
            },
          },
          template:
            '<a class="router-link-stub"><slot /></a>',
        },
      },
    },
  })
}

describe('AppBreadcrumb', () => {
  beforeEach(() => {
    currentRoute = {
      name: 'home',
      params: {},
      query: {},
      meta: {
        breadcrumbKey: 'home',
      },
    }
  })

  it('does not duplicate a top-level page title with a one-item breadcrumb', () => {
    const wrapper = mountBreadcrumb()

    expect(
      wrapper.find('.app-breadcrumb').exists()
    ).toBe(false)
  })

  it('renders a deep route as links followed by one current item', () => {
    currentRoute = {
      name: 'article-details',
      params: {
        articleId: '9',
      },
      query: {
        skillId: '42',
        departmentId: '3',
      },
      meta: {
        breadcrumbKey:
          'article-details',
      },
    }

    const wrapper = mountBreadcrumb()

    expect(
      wrapper.find('.app-breadcrumb').exists()
    ).toBe(true)

    expect(wrapper.text()).toContain('Навыки')
    expect(wrapper.text()).toContain('Навык')
    expect(wrapper.text()).toContain('Статьи')
    expect(wrapper.text()).toContain('Статья')

    const links = wrapper.findAllComponents({
      name: 'RouterLink',
    })

    expect(links).toHaveLength(4)
    expect(links[1].props('to')).toEqual({
      name: 'skills',
      query: {
        departmentId: '3',
      },
    })

    expect(
      wrapper
        .find('[aria-current="page"]')
        .text()
    ).toBe('Статья')
  })

  it('builds the full assessment hierarchy when navigation carries skill and article ids', () => {
    currentRoute = {
      name: 'assessment',
      params: {
        assessmentId: '17',
      },
      query: {
        assignmentId: '5',
        skillId: '42',
        articleId: '9',
      },
      meta: {
        breadcrumbKey: 'assessment',
      },
    }

    const wrapper = mountBreadcrumb()

    expect(
      wrapper
        .findAll('.app-breadcrumb__item')
        .map((item) => item.text())
    ).toEqual([
      'Навыки',
      'Навык',
      'Статьи',
      'Статья',
      'Ассессмент',
    ])
  })

  it('uses loaded entity names from the shared breadcrumb context', () => {
    currentRoute = {
      name: 'article-details',
      params: {
        articleId: '9',
      },
      query: {
        skillId: '42',
      },
      meta: {
        breadcrumbKey:
          'article-details',
      },
    }

    const breadcrumbContext =
      createBreadcrumbContextStore()

    breadcrumbContext.remember({
      skillId: 42,
      skillName: 'Программирование',
      articleId: 9,
      articleTitle: 'ООП',
    })

    const wrapper = mountBreadcrumb(
      breadcrumbContext
    )

    expect(
      wrapper
        .findAll('.app-breadcrumb__item')
        .map((item) => item.text())
    ).toEqual([
      'Навыки',
      'Программирование',
      'Статьи',
      'ООП',
    ])
  })

  it('keeps remembered parent names when the assessment page adds its own title', () => {
    currentRoute = {
      name: 'assessment',
      params: {
        assessmentId: '17',
      },
      query: {
        skillId: '42',
        articleId: '9',
      },
      meta: {
        breadcrumbKey: 'assessment',
      },
    }

    const breadcrumbContext =
      createBreadcrumbContextStore()

    breadcrumbContext.remember({
      skillId: 42,
      skillName: 'Программирование',
      articleId: 9,
      articleTitle: 'ООП',
    })

    breadcrumbContext.remember({
      skillId: 42,
      articleId: 9,
      assessmentId: 17,
      assessmentTitle: 'Наследование',
    })

    const wrapper = mountBreadcrumb(
      breadcrumbContext
    )

    expect(
      wrapper
        .findAll('.app-breadcrumb__item')
        .map((item) => item.text())
    ).toEqual([
      'Навыки',
      'Программирование',
      'Статьи',
      'ООП',
      'Наследование',
    ])
  })

  it('renders a deterministic desktop back control to the parent breadcrumb route', () => {
    currentRoute = {
      name: 'article-details',
      params: {
        articleId: '9',
      },
      query: {
        skillId: '42',
        departmentId: '3',
      },
      meta: {
        breadcrumbKey: 'article-details',
      },
    }

    const wrapper = mountBreadcrumb()
    const back = wrapper.find('.app-breadcrumb__back')

    expect(back.exists()).toBe(true)
    expect(back.attributes('aria-label')).toBe('Назад: Статьи')

    const links = wrapper.findAllComponents({
      name: 'RouterLink',
    })

    expect(links[0].props('to')).toEqual({
      name: 'skill-articles',
      params: {
        skillId: '42',
      },
      query: {
        departmentId: '3',
      },
    })
  })

})

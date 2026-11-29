<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'

import { UiButton, UiTag } from '@/components/ui'
import { useAuthStore } from '@/stores/auth'
import { WORKSPACE_ROLE_LABELS } from '@/utils/workspaceRole'

const authStore = useAuthStore()
const router = useRouter()

const displayName = computed(() => {
  if (authStore.fullName) {
    return authStore.fullName
  }

  const person = authStore.user?.person

  if (person) {
    const nestedName = [
      person.firstName,
      person.middleName,
      person.lastName,
    ]
      .filter(Boolean)
      .join(' ')
      .trim()

    if (nestedName) {
      return nestedName
    }
  }

  return (
    authStore.user?.fullName ||
    authStore.loginName ||
    authStore.email ||
    'Пользователь'
  )
})

const roleLabels = {
  ADMIN: 'Администратор',
  MENTOR: 'Наставник',
  EMPLOYEE: 'Сотрудник',
}

const roleNames = computed(() => {
  return authStore.roles
    .map((role) => {
      if (typeof role === 'string') {
        return roleLabels[role] ?? role
      }

      const value =
        role?.name ??
        role?.code ??
        role?.authority ??
        ''

      return roleLabels[value] ?? value
    })
    .filter(Boolean)
})

const roleText = computed(() => {
  return roleNames.value.length
    ? roleNames.value.join(', ')
    : 'Роль не указана'
})

const workspaceRoleText = computed(() => {
  return (
    WORKSPACE_ROLE_LABELS[
      authStore.workspaceRole
    ] ?? 'Не выбран'
  )
})

const workspaceSummary = computed(() => {
  switch (authStore.workspaceRole) {
    case 'ADMIN':
      return {
        title: 'Рабочее пространство администратора',
        description:
          'Управление корпоративной структурой, назначениями, доступом пользователей и учебным контентом.',
        areas: [
          'Корпоративная структура',
          'Назначения',
          'Доступ пользователей',
          'Учебный контент',
        ],
      }

    case 'MENTOR':
      return {
        title: 'Рабочее пространство наставника',
        description:
          'Работа с навыками, статьями, вопросами и ассессментами, а также просмотр назначенной нагрузки наставников.',
        areas: [
          'Мои навыки',
          'Учебный контент',
          'Моя нагрузка',
          'Результаты',
        ],
      }

    case 'EMPLOYEE':
      return {
        title: 'Рабочее пространство сотрудника',
        description:
          'Доступ к назначенным навыкам, учебным материалам, тестированию и собственным результатам.',
        areas: [
          'Навыки',
          'Статьи',
          'Тестирование',
          'Результаты',
        ],
      }

    default:
      return {
        title: 'Рабочее пространство',
        description:
          'Выберите доступный рабочий режим в верхней панели.',
        areas: [],
      }
  }
})

const employeeActions = computed(() => {
  if (!authStore.isEmployeeMode) {
    return []
  }

  return [
    {
      title: 'Мои навыки',
      description: 'Откройте доступные навыки, статьи и учебные материалы.',
      icon: 'pi pi-book',
      route: { name: 'skills' },
      action: 'Перейти к навыкам',
    },
    {
      title: 'Мои результаты',
      description: 'Посмотрите завершённые ассессменты и результаты своих попыток.',
      icon: 'pi pi-chart-bar',
      route: { name: 'results' },
      action: 'Открыть результаты',
    },
    {
      title: 'Профиль',
      description: 'Проверьте данные учётной записи и текущий рабочий режим.',
      icon: 'pi pi-user',
      route: { name: 'profile' },
      action: 'Открыть профиль',
    },
  ]
})

const mentorActions = computed(() => {
  if (!authStore.isMentorMode) {
    return []
  }

  return [
    {
      title: 'Темы и вопросы',
      description: 'Откройте учебный контент навыка и банк вопросов.',
      icon: 'pi pi-list-check',
      route: { name: 'mentor-topics' },
      action: 'Открыть контент',
    },
    {
      title: 'Создать ассессмент',
      description: 'Соберите ассессмент из вопросов выбранной темы и назначьте его командам.',
      icon: 'pi pi-file-edit',
      route: { name: 'mentor-assessment-create' },
      action: 'Создать ассессмент',
    },
    {
      title: 'Статьи',
      description: 'Управляйте статьями, материалами и привязанными ассессментами.',
      icon: 'pi pi-book',
      route: { name: 'mentor-articles' },
      action: 'Открыть статьи',
    },
    {
      title: 'Моя нагрузка',
      description: 'Посмотрите назначенные навыки, команды и часы.',
      icon: 'pi pi-calendar',
      route: { name: 'mentor-workload' },
      action: 'Открыть нагрузку',
    },
    {
      title: 'Результаты',
      description: 'Посмотрите попытки сотрудников по ассессментам и командам.',
      icon: 'pi pi-chart-bar',
      route: { name: 'results' },
      action: 'Открыть результаты',
    },
  ]
})

const adminActions = computed(() => {
  if (!authStore.isAdminMode) {
    return []
  }

  return [
    {
      title: 'Пользователи',
      description: 'Управляйте учётными записями, профилями и ролями.',
      icon: 'pi pi-users',
      route: { name: 'admin-users' },
      action: 'Открыть пользователей',
    },
    {
      title: 'Команды',
      description: 'Создавайте учебные команды и управляйте их составом.',
      icon: 'pi pi-sitemap',
      route: { name: 'admin-teams' },
      action: 'Открыть команды',
    },
    {
      title: 'Навыки',
      description: 'Управляйте справочником навыков и их связями.',
      icon: 'pi pi-book',
      route: { name: 'admin-skills' },
      action: 'Открыть навыки',
    },
    {
      title: 'Нагрузка наставников',
      description: 'Назначайте наставников, команды, часы и учебные периоды.',
      icon: 'pi pi-calendar-plus',
      route: { name: 'admin-mentoring' },
      action: 'Открыть нагрузку',
    },
  ]
})

const adminSecondaryActions = computed(() => {
  if (!authStore.isAdminMode) {
    return []
  }

  return [
    { label: 'Департаменты', route: { name: 'admin-departments' } },
    { label: 'Роли и права', route: { name: 'admin-roles' } },
    { label: 'Навыки департаментов', route: { name: 'admin-department-skills' } },
    { label: 'Наставники и навыки', route: { name: 'admin-mentor-skills' } },
  ]
})

async function refreshUser() {
  try {
    await authStore.refreshIdentity()
  } catch {
    if (!authStore.isAuthenticated) {
      await router.replace({
        name: 'login',
        query: {
          redirect: '/',
        },
      })
    }
  }
}
</script>

<template>
  <div class="home-view">
    <section class="welcome-panel">
      <div class="welcome-panel__content">
        <p class="welcome-panel__eyebrow">
          Skill Check PRO
        </p>

        <h1 class="welcome-panel__title">
          Добро пожаловать, {{ displayName }}
        </h1>

        <p class="welcome-panel__description">
          <template v-if="authStore.isEmployeeMode">
            Продолжайте обучение, открывайте свои навыки и просматривайте результаты ассессментов.
          </template>
          <template v-else-if="authStore.isMentorMode">
            Управляйте учебным контентом, создавайте ассессменты и проверяйте результаты сотрудников.
          </template>
          <template v-else-if="authStore.isAdminMode">
            Управляйте пользователями, корпоративной структурой и нагрузкой наставников.
          </template>
          <template v-else>
            Это обзор текущего рабочего пространства и доступных направлений работы.
          </template>
        </p>
      </div>

      <div class="workspace-badge" aria-label="Текущий рабочий режим">
        <span class="workspace-badge__label">
          Текущий режим
        </span>

        <strong class="workspace-badge__value">
          {{ workspaceRoleText }}
        </strong>
      </div>
    </section>

    <section class="home-grid">
      <article class="home-panel home-panel--workspace">
        <div class="home-panel__header">
          <div>
            <p class="home-panel__eyebrow">
              Рабочая область
            </p>

            <h2>{{ workspaceSummary.title }}</h2>
          </div>
        </div>

        <p class="home-panel__description">
          {{ workspaceSummary.description }}
        </p>

        <div
          v-if="authStore.isEmployeeMode"
          class="employee-quick-actions"
        >
          <article
            v-for="action in employeeActions"
            :key="action.title"
            class="employee-quick-action"
          >
            <div class="employee-quick-action__icon" aria-hidden="true">
              <i :class="action.icon" />
            </div>

            <div class="employee-quick-action__copy">
              <h3>{{ action.title }}</h3>
              <p>{{ action.description }}</p>
            </div>

            <UiButton
              :to="action.route"
              variant="primary"
            >
              {{ action.action }}
            </UiButton>
          </article>
        </div>

        <div
          v-else-if="authStore.isMentorMode"
          class="employee-quick-actions mentor-quick-actions"
        >
          <article
            v-for="action in mentorActions"
            :key="action.title"
            class="employee-quick-action"
          >
            <div class="employee-quick-action__icon" aria-hidden="true">
              <i :class="action.icon" />
            </div>

            <div class="employee-quick-action__copy">
              <h3>{{ action.title }}</h3>
              <p>{{ action.description }}</p>
            </div>

            <UiButton
              :to="action.route"
              :variant="action.title === 'Создать ассессмент' ? 'primary' : 'secondary'"
            >
              {{ action.action }}
            </UiButton>
          </article>
        </div>

        <div
          v-else-if="authStore.isAdminMode"
          class="admin-home-actions"
        >
          <div class="employee-quick-actions admin-quick-actions">
            <article
              v-for="action in adminActions"
              :key="action.title"
              class="employee-quick-action"
            >
              <div class="employee-quick-action__icon" aria-hidden="true">
                <i :class="action.icon" />
              </div>

              <div class="employee-quick-action__copy">
                <h3>{{ action.title }}</h3>
                <p>{{ action.description }}</p>
              </div>

              <UiButton
                :to="action.route"
                :variant="action.title === 'Нагрузка наставников' ? 'primary' : 'secondary'"
              >
                {{ action.action }}
              </UiButton>
            </article>
          </div>

          <div class="admin-home-secondary-actions" aria-label="Дополнительные разделы администрирования">
            <UiButton
              v-for="action in adminSecondaryActions"
              :key="action.label"
              :to="action.route"
              variant="ghost"
              size="sm"
            >
              {{ action.label }}
            </UiButton>
          </div>
        </div>

        <template v-else>
          <div
            v-if="workspaceSummary.areas.length"
            class="workspace-areas"
            aria-label="Доступные направления работы"
          >
            <UiTag
              v-for="area in workspaceSummary.areas"
              :key="area"
              variant="secondary"
            >
              {{ area }}
            </UiTag>
          </div>
        </template>
      </article>

      <article class="home-panel">
        <div class="home-panel__header">
          <div>
            <p class="home-panel__eyebrow">
              Учётная запись
            </p>

            <h2>Текущая сессия</h2>
          </div>
        </div>

        <dl class="account-summary">
          <div class="account-summary__item">
            <dt>Пользователь</dt>
            <dd>{{ displayName }}</dd>
          </div>

          <div class="account-summary__item">
            <dt>Роли</dt>
            <dd>{{ roleText }}</dd>
          </div>

          <div class="account-summary__item">
            <dt>Рабочий режим</dt>
            <dd>{{ workspaceRoleText }}</dd>
          </div>
        </dl>

        <div class="home-panel__actions">
          <UiButton
            type="button"
            :loading="authStore.syncingIdentity"
            loading-text="Обновление..."
            @click="refreshUser"
          >
            Обновить данные
          </UiButton>
        </div>
      </article>
    </section>
  </div>
</template>

<style scoped>
.home-view {
  display: grid;
  gap: var(--st-space-section);
}

.welcome-panel {
  padding: clamp(22px, 4vw, 34px);

  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 24px;

  color: var(--st-text);
  background: var(--st-surface);

  border: 1px solid var(--st-border);
  border-radius: var(--st-radius-card);
  box-shadow: var(--st-shadow-card);
}

.welcome-panel__eyebrow,
.home-panel__eyebrow {
  margin: 0 0 8px;

  color: var(--st-primary);

  font-size: 12px;
  font-weight: var(--st-font-weight-bold);
  text-transform: uppercase;
  letter-spacing: 0.08em;
}

.welcome-panel__title {
  max-width: 760px;
  margin: 0;

  font-size: clamp(28px, 4vw, 42px);
  line-height: 1.08;
  letter-spacing: -0.025em;
}

.welcome-panel__description {
  max-width: 720px;
  margin: 14px 0 0;

  color: var(--st-text-secondary);

  font-size: 15px;
  line-height: 1.65;
}

.workspace-badge {
  min-width: 180px;
  padding: 14px 16px;

  display: grid;
  gap: 4px;

  background: var(--st-primary-soft);
  border: 1px solid var(--st-border);
  border-radius: var(--st-radius-lg);
}

.workspace-badge__label {
  color: var(--st-text-secondary);
  font-size: 12px;
}

.workspace-badge__value {
  color: var(--st-primary-soft-text);
  font-size: 15px;
}

.home-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(280px, 0.65fr);
  gap: var(--st-space-section);
}

.home-panel {
  min-width: 0;
  padding: var(--st-space-card);

  display: grid;
  align-content: start;
  gap: 16px;

  color: var(--st-text);
  background: var(--st-surface);

  border: 1px solid var(--st-border);
  border-radius: var(--st-radius-card);
  box-shadow: var(--st-shadow-card);
}

.home-panel--workspace {
  min-height: 100%;
}

.home-panel__header h2,
.home-panel__description,
.home-panel__hint {
  margin: 0;
}

.home-panel__header h2 {
  font-size: 20px;
}

.home-panel__description,
.home-panel__hint {
  color: var(--st-text-secondary);
  line-height: 1.6;
}

.home-panel__description {
  font-size: 14px;
}

.home-panel__hint {
  padding: 12px 14px;

  background: var(--st-surface-muted);
  border: 1px solid var(--st-border);
  border-radius: var(--st-radius-md);

  font-size: 13px;
}

.workspace-areas {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.employee-quick-actions {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 220px), 1fr));
  gap: 12px;
}

.employee-quick-action {
  min-width: 0;
  padding: 16px;

  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  align-content: start;
  gap: 12px;

  background: var(--st-surface-muted);
  border: 1px solid var(--st-border);
  border-radius: var(--st-radius-md);
}

.employee-quick-action__icon {
  width: 42px;
  height: 42px;

  display: grid;
  place-items: center;

  color: var(--st-primary-soft-text);
  background: var(--st-primary-soft);
  border-radius: var(--st-radius-control);
}

.employee-quick-action__copy {
  min-width: 0;
  display: grid;
  gap: 5px;
}

.employee-quick-action h3,
.employee-quick-action p {
  margin: 0;
}

.employee-quick-action h3 {
  font-size: var(--st-font-lg);
  line-height: var(--st-line-tight);
}

.employee-quick-action p {
  color: var(--st-text-secondary);
  font-size: var(--st-font-sm);
  line-height: var(--st-line-normal);
}

.employee-quick-action :deep(.st-ui-link-button) {
  grid-column: 1 / -1;
  justify-self: start;
}

.account-summary {
  margin: 0;
  display: grid;
  gap: 12px;
}

.account-summary__item {
  padding-bottom: 12px;

  display: grid;
  gap: 4px;

  border-bottom: 1px solid var(--st-border);
}

.account-summary__item:last-child {
  padding-bottom: 0;
  border-bottom: 0;
}

.account-summary dt {
  color: var(--st-text-muted);
  font-size: 12px;
}

.account-summary dd {
  margin: 0;
  overflow-wrap: anywhere;

  color: var(--st-text);
  font-size: 14px;
  font-weight: var(--st-font-weight-bold);
}

.home-panel__actions {
  margin-top: auto;
  padding-top: 4px;
}

@media (max-width: 860px) {
  .welcome-panel,
  .home-grid {
    grid-template-columns: 1fr;
  }

  .workspace-badge {
    min-width: 0;
  }
}

@media (max-width: 480px) {
  .home-view {
    gap: 14px;
  }

  .welcome-panel,
  .home-panel {
    border-radius: var(--st-radius-lg);
  }
}

.admin-home-actions {
  display: grid;
  gap: 12px;
}

.admin-home-secondary-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

@media (max-width: 480px) {
  .admin-home-secondary-actions,
  .admin-home-secondary-actions :deep(.st-ui-link-button) {
    width: 100%;
  }
}

</style>

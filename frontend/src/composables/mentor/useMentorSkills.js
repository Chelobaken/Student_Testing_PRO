import {
  computed,
  ref,
} from 'vue'

import {
  membershipsApi,
  skillsApi,
} from '@/api'

import {
  useAuthStore,
} from '@/stores/auth'

import {
  getSharedLearningContextCache,
  invalidateLearningContextCache,
} from '@/utils/learningContextCache'

import {
  loadMentorSkillContext,
} from '@/utils/mentorSkillContext'

import {
  assertAssignableMentorMembership,
  isAssignableMentorMembership,
  MentorMembershipEligibilityError,
} from '@/utils/mentorMembershipEligibility'

export function useMentorSkills() {
  const authStore = useAuthStore()

  const loadingSkills = ref(false)
  const skillMemberships = ref([])
  const skills = ref([])

  /*
   * SkillMembership — основной контекст наставника.
   * Именно membership нужен Topics API и другим mentor-сценариям,
   * поэтому храним выбранным прежде всего его ID.
   */
  const selectedMembershipId = ref('')

  /*
   * Исторические membership оставляем в skillMemberships,
   * чтобы экраны вроде нагрузки могли корректно показать уже
   * существующие связи. Но для новых mentor-действий и выбора
   * в UI используем только реально активные назначения.
   */
  const activeSkillMemberships = computed(() => {
    return skillMemberships.value.filter(
      isAssignableMentorMembership
    )
  })

  const selectedMembership = computed(() => {
    return activeSkillMemberships.value.find(
      (membership) =>
        String(membership.id) ===
        String(selectedMembershipId.value)
    ) ?? null
  })

  const selectedSkill = computed(() => {
    const membership =
      selectedMembership.value

    if (!membership) {
      return null
    }

    return skills.value.find(
      (skill) =>
        Number(skill.id) ===
        Number(membership.skillId)
    ) ?? null
  })

  /*
   * Совместимость с уже существующими mentor views.
   * Они по-прежнему могут работать через selectedSkillId,
   * но setter всегда переводит выбор в конкретный membership.
   */
  const selectedSkillId = computed({
    get() {
      return selectedMembership.value
        ? String(
            selectedMembership.value
              .skillId
          )
        : ''
    },

    set(value) {
      if (
        value === null ||
        value === undefined ||
        value === ''
      ) {
        selectedMembershipId.value = ''
        return
      }

      const current =
        selectedMembership.value

      if (
        current &&
        String(current.skillId) ===
          String(value)
      ) {
        return
      }

      const matchingMemberships =
        activeSkillMemberships.value.filter(
          (item) =>
            String(item.skillId) ===
            String(value)
        )

      selectedMembershipId.value =
        matchingMemberships.length === 1
          ? String(matchingMemberships[0].id)
          : ''
    },
  })

  const skillOptions = computed(() => {
    const activeSkillIds = new Set(
      activeSkillMemberships.value
        .map((membership) =>
          Number(membership.skillId)
        )
        .filter(Boolean)
    )

    return skills.value
      .filter((skill) =>
        activeSkillIds.has(
          Number(skill.id)
        )
      )
      .map((skill) => ({
        // Строкой, как и selectedSkillId: Select сравнивает значения строго.
        value: String(skill.id),
        label:
          skill.name ??
          'Навык без названия',
      }))
  })

  const membershipOptions = computed(() => {
    const membershipCountBySkill =
      activeSkillMemberships.value.reduce(
        (map, membership) => {
          const key =
            String(
              membership.skillId
            )

          map.set(
            key,
            (map.get(key) ?? 0) + 1
          )

          return map
        },
        new Map()
      )

    const membershipIndexBySkill = new Map()

    return activeSkillMemberships.value.map(
      (membership) => {
        const skill =
          skills.value.find(
            (item) =>
              Number(item.id) ===
              Number(
                membership.skillId
              )
          )

        const baseLabel =
          skill?.name ??
          'Навык без названия'

        const duplicates =
          membershipCountBySkill.get(
            String(
              membership.skillId
            )
          ) ?? 0

        const adminSuffix =
          authStore.isAdminMode
            ? ` — наставник #${membership.personId ?? '?'} · назначение #${membership.id}`
            : ''

        const duplicateKey = String(
          membership.skillId
        )
        const duplicateIndex =
          (membershipIndexBySkill.get(
            duplicateKey
          ) ?? 0) + 1

        membershipIndexBySkill.set(
          duplicateKey,
          duplicateIndex
        )

        return {
          // Строкой, как и selectedMembershipId: иначе Select не узнаёт выбранное
          // значение и показывает заглушку «Выберите навык».
          value: String(membership.id),
          skillId:
            membership.skillId,
          label: authStore.isAdminMode
            ? `${baseLabel}${adminSuffix}`
            : duplicates > 1
              ? `${baseLabel} — назначение ${duplicateIndex}`
              : baseLabel,
        }
      }
    )
  })

  async function ensureSelectedMembershipActive() {
    const current =
      selectedMembership.value

    if (!current) {
      throw new MentorMembershipEligibilityError(
        'Выберите активное назначение наставника.'
      )
    }

    const response =
      await membershipsApi
        .getSkillMembership(
          current.id
        )

    const refreshed = response?.data

    if (refreshed?.id) {
      skillMemberships.value =
        skillMemberships.value.map(
          (membership) =>
            Number(membership.id) ===
            Number(refreshed.id)
              ? refreshed
              : membership
        )
    }

    try {
      return assertAssignableMentorMembership(
        refreshed,
        {
          expectedMembershipId:
            current.id,
          expectedSkillId:
            current.skillId,
          expectedPersonId:
            authStore.isAdminMode
              ? null
              : authStore.personId,
        }
      )
    } catch (error) {
      selectedMembershipId.value = ''
      invalidateLearningContextCache(authStore)
      throw error
    }
  }

  async function loadMentorSkills({
    preferredSkillId = null,
    preferredMembershipId = null,
  } = {}) {
    loadingSkills.value = true

    try {
      const context = await loadMentorSkillContext({
        authStore,
        membershipsApi,
        skillsApi,
        cache: getSharedLearningContextCache(authStore),
      })

      skillMemberships.value = context.memberships
      skills.value = context.skills

      const preferredMembership =
        preferredMembershipId
          ? activeSkillMemberships.value
              .find(
                (item) =>
                  String(item.id) ===
                  String(
                    preferredMembershipId
                  )
              )
          : null

      if (preferredMembership) {
        selectedMembershipId.value =
          String(
            preferredMembership.id
          )

        return skills.value
      }

      const preferredSkillMemberships =
        preferredSkillId
          ? activeSkillMemberships.value
              .filter(
                (item) =>
                  String(
                    item.skillId
                  ) ===
                  String(
                    preferredSkillId
                  )
              )
          : []

      if (
        preferredSkillMemberships.length === 1
      ) {
        selectedMembershipId.value =
          String(
            preferredSkillMemberships[0].id
          )
      } else if (
        activeSkillMemberships.value
          .length === 1
      ) {
        selectedMembershipId.value =
          String(
            activeSkillMemberships.value[0]
              .id
          )
      } else {
        selectedMembershipId.value = ''
      }

      return skills.value
    } finally {
      loadingSkills.value = false
    }
  }

  return {
    loadingSkills,
    skillMemberships,
    activeSkillMemberships,
    skills,
    selectedMembershipId,
    selectedMembership,
    selectedSkillId,
    selectedSkill,
    skillOptions,
    membershipOptions,
    ensureSelectedMembershipActive,
    loadMentorSkills,
  }
}

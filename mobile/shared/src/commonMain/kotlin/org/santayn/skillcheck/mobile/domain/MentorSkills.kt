package org.santayn.skillcheck.mobile.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.santayn.skillcheck.mobile.core.storage.KeyValueStore
import org.santayn.skillcheck.mobile.data.model.MembershipDto
import org.santayn.skillcheck.mobile.data.model.MembershipStatus
import org.santayn.skillcheck.mobile.data.model.SkillDto

/**
 * Выбранное назначение наставника (skill membership), общее для всех
 * наставнических экранов: Темы, Вопросы, Статьи, Шаблоны курса, Создание ассессмента.
 * Аналог selectedMembershipId из composables/mentor/useMentorSkills.js.
 */
class MentorSkillSelection(private val store: KeyValueStore) {
    private val _membershipId = MutableStateFlow(store.getString(KEY)?.toIntOrNull())
    val membershipId: StateFlow<Int?> = _membershipId.asStateFlow()

    fun select(membershipId: Int?) {
        _membershipId.value = membershipId
        store.putString(KEY, membershipId?.toString())
    }

    private companion object {
        const val KEY = "mentor_selected_membership"
    }
}

/** utils/mentorMembershipEligibility.js: isAssignableMentorMembership. */
fun MembershipDto.isAssignableMentorMembership(): Boolean =
    role == MENTOR_SKILL_ROLE && status == MembershipStatus.ACTIVE && removedAtUtc == null

/** Вариант выбора «навык наставника». */
data class MentorMembershipOption(
    val membership: MembershipDto,
    val skill: SkillDto?,
    val label: String,
) {
    val membershipId: Int get() = membership.id
    val skillId: Int? get() = membership.skillId
}

/**
 * Подписи вариантов как в useMentorSkills.membershipOptions:
 * в режиме админа — с номером наставника и назначения,
 * у наставника — «назначение N» при дублях.
 */
fun buildMentorMembershipOptions(
    context: MentorSkillContext,
    isAdmin: Boolean,
    personNames: Map<Int, String> = emptyMap(),
): List<MentorMembershipOption> {
    val active = context.memberships.filter { it.isAssignableMentorMembership() }
    val countBySkill = active.groupingBy { it.skillId }.eachCount()
    val indexBySkill = mutableMapOf<Int?, Int>()
    return active.map { membership ->
        val skill = context.skills.firstOrNull { it.id == membership.skillId }
        val base = skill?.name ?: "Навык без названия"
        val index = (indexBySkill[membership.skillId] ?: 0) + 1
        indexBySkill[membership.skillId] = index
        val label = when {
            isAdmin -> {
                val mentor = membership.personId?.let { personNames[it] } ?: "наставник #${membership.personId ?: "?"}"
                "$base — $mentor"
            }
            (countBySkill[membership.skillId] ?: 0) > 1 -> "$base — назначение $index"
            else -> base
        }
        MentorMembershipOption(membership, skill, label)
    }
}

/**
 * Выбор назначения при загрузке: предпочитаемое → единственное по навыку → единственное вообще.
 */
fun resolveMentorMembership(
    options: List<MentorMembershipOption>,
    preferredMembershipId: Int?,
    preferredSkillId: Int?,
): MentorMembershipOption? {
    options.firstOrNull { it.membershipId == preferredMembershipId }?.let { return it }
    if (preferredSkillId != null) {
        val bySkill = options.filter { it.skillId == preferredSkillId }
        if (bySkill.isNotEmpty()) return bySkill.first()
    }
    return options.singleOrNull() ?: options.firstOrNull()
}

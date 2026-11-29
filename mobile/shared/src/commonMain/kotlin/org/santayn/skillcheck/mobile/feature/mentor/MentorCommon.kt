package org.santayn.skillcheck.mobile.feature.mentor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.santayn.skillcheck.mobile.core.session.SessionManager
import org.santayn.skillcheck.mobile.core.session.WorkspaceRole
import org.santayn.skillcheck.mobile.core.ui.AppCard
import org.santayn.skillcheck.mobile.core.ui.Banner
import org.santayn.skillcheck.mobile.core.ui.SelectField
import org.santayn.skillcheck.mobile.core.ui.SelectOption
import org.santayn.skillcheck.mobile.core.ui.Tone
import org.santayn.skillcheck.mobile.data.api.MembershipsApi
import org.santayn.skillcheck.mobile.data.api.UsersApi
import org.santayn.skillcheck.mobile.domain.ContextCache
import org.santayn.skillcheck.mobile.domain.MentorContextLoader
import org.santayn.skillcheck.mobile.domain.MentorMembershipOption
import org.santayn.skillcheck.mobile.domain.MentorSkillSelection
import org.santayn.skillcheck.mobile.domain.buildMentorMembershipOptions
import org.santayn.skillcheck.mobile.domain.isAssignableMentorMembership
import org.santayn.skillcheck.mobile.domain.resolveMentorMembership

/** Состояние выбора «навык наставника». */
data class MentorPickerState(
    val loading: Boolean = true,
    val options: List<MentorMembershipOption> = emptyList(),
    val selected: MentorMembershipOption? = null,
    val error: String? = null,
) {
    val selectedMembershipId: Int? get() = selected?.membershipId
    val selectedSkillId: Int? get() = selected?.skillId
}

/**
 * Загрузка и выбор назначения наставника (composables/mentor/useMentorSkills.js).
 * В режиме администратора доступны все активные назначения наставников.
 */
class MentorSkillsHolder(
    role: WorkspaceRole,
    private val session: SessionManager,
    private val loader: MentorContextLoader,
    private val selection: MentorSkillSelection,
    private val memberships: MembershipsApi,
    private val users: UsersApi,
    private val cache: ContextCache,
) {
    val isAdmin = role == WorkspaceRole.ADMIN
    private val _state = MutableStateFlow(MentorPickerState())
    val state: StateFlow<MentorPickerState> = _state.asStateFlow()

    suspend fun load(preferredSkillId: Int? = null, force: Boolean = false) {
        _state.update { it.copy(loading = true, error = null) }
        try {
            if (force) cache.invalidate("mentor:")
            val context = loader.load(session.currentUser?.personId, isAdmin)
            val names = if (isAdmin) {
                cache.load("people:all", ContextCache.REFERENCE_TTL) { users.getPeople() }.associate { it.id to it.fullName }
            } else {
                emptyMap()
            }
            val options = buildMentorMembershipOptions(context, isAdmin, names)
            val selected = resolveMentorMembership(
                options,
                preferredMembershipId = if (preferredSkillId == null) selection.membershipId.value else null,
                preferredSkillId = preferredSkillId,
            )
            selection.select(selected?.membershipId)
            _state.value = MentorPickerState(loading = false, options = options, selected = selected)
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, error = e.message ?: "Не удалось загрузить навыки наставника") }
            throw e
        }
    }

    /** Список навыков не загрузился (например, не было связи). */
    val needsLoad: Boolean get() = _state.value.options.isEmpty() || _state.value.error != null

    fun select(membershipId: Int?) {
        val option = _state.value.options.firstOrNull { it.membershipId == membershipId }
        selection.select(option?.membershipId)
        _state.update { it.copy(selected = option) }
    }

    /**
     * Перед изменениями проверяем, что назначение всё ещё активно
     * (ensureSelectedMembershipActive).
     */
    suspend fun ensureSelectedActive(): MentorMembershipOption {
        val current = _state.value.selected ?: error("Выберите навык наставника.")
        val fresh = memberships.getSkillMembership(current.membershipId)
        val personOk = isAdmin || fresh.personId == session.currentUser?.personId
        if (!fresh.isAssignableMentorMembership() || fresh.skillId != current.skillId || !personOk) {
            cache.invalidate("mentor:")
            select(null)
            error("Назначение наставника больше не активно. Выберите навык наставника заново.")
        }
        return current
    }
}

/** Карточка выбора навыка наставника для верхней части экранов. */
@Composable
fun MentorSkillSelector(
    state: MentorPickerState,
    onSelect: (Int?) -> Unit,
    isAdmin: Boolean,
    extra: @Composable () -> Unit = {},
) {
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                state.error != null -> Banner(state.error, Tone.DANGER)
                !state.loading && state.options.isEmpty() -> Banner(
                    if (isAdmin) {
                        "Нет активных назначений наставников на навыки. Создайте их в разделе «Наставники и навыки»."
                    } else {
                        "Вы пока не закреплены ни за одним навыком. Обратитесь к администратору."
                    },
                    Tone.WARNING,
                )
                else -> SelectField(
                    label = if (isAdmin) "Навык и наставник" else "Навык",
                    options = state.options.map { SelectOption(it.membershipId, it.label) },
                    selected = state.selectedMembershipId,
                    onSelect = onSelect,
                    enabled = !state.loading,
                    placeholder = if (state.loading) "Загрузка…" else "Выберите навык",
                )
            }
            extra()
            if (isAdmin) {
                Text(
                    "Режим администратора: изменения выполняются от имени выбранного назначения наставника.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

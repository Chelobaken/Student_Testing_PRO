package org.santayn.skillcheck.mobile.a11y

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import org.santayn.skillcheck.mobile.core.ui.design.DesignTheme
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.santayn.skillcheck.mobile.core.network.ConnectivityObserver
import org.santayn.skillcheck.mobile.core.network.NetworkStatus
import org.santayn.skillcheck.mobile.core.platform.SilentSpeaker
import org.santayn.skillcheck.mobile.core.platform.SpeechProblem
import org.santayn.skillcheck.mobile.core.ui.SpeechProblemHost
import org.santayn.skillcheck.mobile.core.platform.TextSpeaker
import org.santayn.skillcheck.mobile.core.storage.AppSettings
import org.santayn.skillcheck.mobile.core.storage.KeyValueStore
import org.santayn.skillcheck.mobile.core.storage.ThemeMode
import org.santayn.skillcheck.mobile.core.ui.AppFab
import org.santayn.skillcheck.mobile.core.ui.AppOutlinedButton
import org.santayn.skillcheck.mobile.core.ui.BusyButton
import org.santayn.skillcheck.mobile.core.ui.AppScreen
import org.santayn.skillcheck.mobile.core.ui.ErrorState
import org.santayn.skillcheck.mobile.core.ui.LocalNetworkStatus
import org.santayn.skillcheck.mobile.core.ui.NetworkBanner
import org.santayn.skillcheck.mobile.core.ui.SkillCheckTheme
import org.santayn.skillcheck.mobile.data.model.MatchingPromptDto
import org.santayn.skillcheck.mobile.data.model.PublicOptionDto
import org.santayn.skillcheck.mobile.data.model.PublicQuestionDto
import org.santayn.skillcheck.mobile.data.model.QuestionType
import org.santayn.skillcheck.mobile.domain.AttemptAnswers
import org.santayn.skillcheck.mobile.feature.profile.DisplaySettings
import org.santayn.skillcheck.mobile.feature.assessments.QuestionCard
import org.santayn.skillcheck.mobile.feature.assessments.ResultHero
import org.santayn.skillcheck.mobile.data.model.SubmitAttemptResponse
import androidx.navigation.compose.rememberNavController
import org.santayn.skillcheck.mobile.core.session.WorkspaceRole
import org.santayn.skillcheck.mobile.core.ui.LoadState
import org.santayn.skillcheck.mobile.data.model.PublicArticleDto
import org.santayn.skillcheck.mobile.feature.home.StudioHome
import org.santayn.skillcheck.mobile.feature.home.LastAttempt
import org.santayn.skillcheck.mobile.feature.home.BusinessHome
import org.santayn.skillcheck.mobile.feature.home.EmployeeHome
import org.santayn.skillcheck.mobile.feature.home.SprintHome
import org.santayn.skillcheck.mobile.navigation.AppNavigationBar
import org.santayn.skillcheck.mobile.navigation.bottomTabsFor
import org.santayn.skillcheck.mobile.feature.learning.ArticleHero
import org.santayn.skillcheck.mobile.feature.learning.SkillItem
import org.santayn.skillcheck.mobile.navigation.AppNavigator
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.asAndroidBitmap

/**
 * UI-тесты доступности на устройстве.
 *
 * - Семантика для TalkBack: роли, состояния, подписи, заголовки, live region.
 * - Автоматические проверки Google Accessibility Assessment Framework (как в Accessibility Scanner):
 *   размер сенсорных целей, контраст текста, наличие подписей у элементов, дубли подписей.
 *   Включены для каждого ассессмента ([enableAccessibilityChecks]): выполняются при каждом действии
 *   (performClick и т. п.) и явно через [tryPerformAccessibilityChecks]; ошибка ATF валит ассессмент.
 *
 * Запуск (эмулятор или телефон по USB): `./gradlew :shared:connectedAndroidDeviceTest`
 */
/*
 * Параметризовано темой оформления: каждая тема из DesignTheme проходит ВСЕ проверки ниже
 * (новая тема подключается автоматически).
 */
@RunWith(Parameterized::class)
class AccessibilityUiTests(private val design: DesignTheme) {

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun themes(): List<DesignTheme> = DesignTheme.entries
    }

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private class MemoryStore : KeyValueStore {
        val map = mutableMapOf<String, String>()
        override fun getString(key: String) = map[key]
        override fun putString(key: String, value: String?) {
            if (value == null) map.remove(key) else map[key] = value
        }
        override fun keys() = map.keys
    }

    private class FixedConnectivity(connected: Boolean) : ConnectivityObserver {
        override val isConnected = MutableStateFlow(connected)
    }

    @Before
    fun setUp() {
        rule.enableAccessibilityChecks()
        startKoin {
            modules(
                module {
                    single<TextSpeaker> { SilentSpeaker() }
                    single { AppSettings(MemoryStore()) }
                }
            )
        }
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    // region данные

    private val single = PublicQuestionDto(
        id = 1, type = QuestionType.SINGLE, text = "Какое устройство хранит данные постоянно?", points = 1.0,
        options = listOf(PublicOptionDto(10, "RAM", 1), PublicOptionDto(11, "SSD", 2), PublicOptionDto(12, "CPU", 3)),
    )
    private val multiple = PublicQuestionDto(
        id = 2, type = QuestionType.MULTIPLE, text = "Выберите устройства ввода", points = 1.0,
        options = listOf(PublicOptionDto(20, "Клавиатура", 1), PublicOptionDto(21, "Мышь", 2), PublicOptionDto(22, "Монитор", 3)),
    )
    private val matching = PublicQuestionDto(
        id = 3, type = QuestionType.MATCHING, text = "Сопоставьте понятия", points = 1.0,
        matchingPrompts = listOf(MatchingPromptDto(1, "Статья"), MatchingPromptDto(2, "Тема")),
        matchingOptions = listOf("Раздел", "Материал"),
    )
    private val text = PublicQuestionDto(id = 4, type = QuestionType.TEXT, text = "Расшифруйте CPU", points = 1.0)

    // endregion

    private fun themed(
        dark: Boolean = false,
        highContrast: Boolean = false,
        textScale: Float = 1f,
        network: NetworkStatus? = null,
        content: @Composable () -> Unit,
    ) = rule.setContent {
        SkillCheckTheme(
            themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT,
            design = design,
            highContrast = highContrast,
            textScale = textScale,
        ) {
            CompositionLocalProvider(LocalNetworkStatus provides network) {
                Surface(color = MaterialTheme.colorScheme.background) { content() }
            }
        }
    }

    /** Все четыре типа вопросов с рабочим состоянием ответов. */
    @Composable
    private fun AssessmentQuestions() {
        var answers by remember { mutableStateOf(AttemptAnswers()) }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            listOf(single, multiple, matching, text).forEachIndexed { index, q ->
                QuestionCard(index, q, answers, enabled = true, onChange = { transform -> answers = transform(answers) })
            }
        }
    }

    private val roleIs = { role: Role -> SemanticsMatcher.expectValue(SemanticsProperties.Role, role) }
    private val isLiveRegion = SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)

    // region семантика вопросов ассессмента

    @Test
    fun singleChoiceOptionIsOneSelectableRadioButton() {
        themed { AssessmentQuestions() }
        // Строка варианта — один элемент (текст и кружок объединены), роль «переключатель».
        rule.onAllNodesWithText("SSD").assertCountEquals(1)
        rule.onNodeWithText("SSD").assert(roleIs(Role.RadioButton)).assertIsNotSelected()
        rule.onNodeWithText("SSD").performClick()
        rule.onNodeWithText("SSD").assertIsSelected()
        rule.onNodeWithText("RAM").assertIsNotSelected()
    }

    @Test
    fun multipleChoiceOptionIsOneCheckbox() {
        themed { AssessmentQuestions() }
        rule.onAllNodesWithText("Мышь").assertCountEquals(1)
        rule.onNodeWithText("Мышь").assert(roleIs(Role.Checkbox)).assertIsOff()
        rule.onNodeWithText("Мышь").performScrollTo().performClick()
        rule.onNodeWithText("Мышь").assertIsOn()
    }

    private fun stateIs(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    @Test
    fun matchingSlotNamesItsPromptAndOffersActions() {
        themed { AssessmentQuestions() }
        val slot = rule.onNodeWithContentDescription("Соответствие для «Статья»").performScrollTo()
        slot.assert(roleIs(Role.Button)).assert(stateIs("не выбрано"))
        // Видимая подсказка не дублируется отдельным элементом — она в описании слота.
        rule.onAllNodesWithText("Статья").assertCountEquals(0)
        // Действие для TalkBack/VoiceOver вместо перетаскивания.
        val action = slot.fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == "Поставить «Раздел»" }
        rule.runOnIdle { action.action() }
        slot.assert(stateIs("Раздел"))
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun matchingWorksByTapsWithoutDragging() {
        themed { AssessmentQuestions() }
        rule.onNodeWithContentDescription("Соответствие для «Тема»").performScrollTo()
        rule.onNodeWithText("Материал").performClick()
        rule.onNodeWithText("Материал").assert(stateIs("выбран, нажмите на подсказку"))
        rule.onNodeWithContentDescription("Соответствие для «Тема»").performClick()
        rule.onNodeWithContentDescription("Соответствие для «Тема»").assert(stateIs("Материал"))
    }

    @Test
    fun matchingWorksByDragAndDrop() {
        themed { AssessmentQuestions() }
        rule.onNodeWithContentDescription("Соответствие для «Тема»").performScrollTo()
        val chip = rule.onNodeWithText("Раздел")
        val chipBounds = chip.fetchSemanticsNode().boundsInRoot
        val row = rule.onNodeWithContentDescription("Соответствие для «Тема»").fetchSemanticsNode().boundsInRoot
        // Слот — правая половина строки.
        val target = Offset(row.right - row.width / 4f, row.center.y) - chipBounds.topLeft
        chip.performTouchInput {
            down(center)
            repeat(12) { step -> moveTo(lerp(center, target, (step + 1) / 12f)) }
            up()
        }
        rule.onNodeWithContentDescription("Соответствие для «Тема»").assert(stateIs("Раздел"))
        saveScreenshot("matching-dragged")
    }

    @Test
    fun questionTextIsHeadingAndHasReadAloudButton() {
        themed { AssessmentQuestions() }
        rule.onNodeWithText("Какое устройство хранит данные постоянно?").assert(isHeading())
        rule.onAllNodesWithContentDescriptionCompat("Прочитать вслух").onFirst().assertHasClickAction()
    }

    // endregion

    // region автоматические проверки ATF в разных режимах отображения

    @Test fun testScreenPassesAtfLight() = atfOnQuestions(dark = false, highContrast = false)
    @Test fun testScreenPassesAtfDark() = atfOnQuestions(dark = true, highContrast = false)
    @Test fun testScreenPassesAtfHighContrastLight() = atfOnQuestions(dark = false, highContrast = true)
    @Test fun testScreenPassesAtfHighContrastDark() = atfOnQuestions(dark = true, highContrast = true)
    @Test fun testScreenPassesAtfWithLargestText() = atfOnQuestions(dark = false, highContrast = false, textScale = 1.5f)

    private fun atfOnQuestions(dark: Boolean, highContrast: Boolean, textScale: Float = 1f) {
        themed(dark, highContrast, textScale) { AssessmentQuestions() }
        rule.onRoot().tryPerformAccessibilityChecks()
        rule.onNodeWithText("SSD").performScrollTo().performClick() // ещё раз — в состоянии «выбрано»
        rule.onNodeWithText("Клавиатура").performScrollTo().performClick()
    }

    @Test
    fun displaySettingsPassAtfAndUseProperRoles() {
        themed { Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { DisplaySettings() } }
        rule.onRoot().tryPerformAccessibilityChecks()
        rule.onNodeWithText("Светлая или тёмная").assert(isHeading())
        rule.onNodeWithText("Крупный").assert(roleIs(Role.RadioButton)).performClick().assertIsSelected()
        rule.onNodeWithText("Высокий контраст").assert(roleIs(Role.Switch)).assertIsOff()
        rule.onNodeWithText("Высокий контраст").performScrollTo().performClick()
        rule.onNodeWithText("Высокий контраст").assertIsOn()
    }

    // endregion

    /**
     * Контроль: проверки ATF действительно включены — заведомо недоступный элемент
     * (кнопка 20 dp без подписи) должен валить проверку.
     */
    @Test
    fun atfChecksAreActiveAndCatchBadControls() {
        themed {
            androidx.compose.foundation.layout.Box(
                Modifier.padding(32.dp).size(20.dp).clickable { }
            )
        }
        val error = runCatching { rule.onRoot().tryPerformAccessibilityChecks() }.exceptionOrNull()
        assertNotNull("ATF должен найти проблему у кнопки 20 dp без подписи", error)
        assertTrue(error!!::class.java.name, error::class.java.name.contains("Accessibility"))
    }

    // region фирменные экраны темы: итог ассессмента, главная, шапка статьи

    @Test
    fun resultHeroAnnouncesScoreAndPassesAtf() {
        themed {
            Column {
                ResultHero(
                    title = "Ассессмент по теме статьи",
                    result = SubmitAttemptResponse(attemptId = 1, score = 2.0, correctCount = 2, totalCount = 4),
                    onBack = {},
                )
            }
        }
        // Итог объявляется сам (заголовок + live region), число верных — одним сообщением; вид — свой у темы.
        when (design) {
            DesignTheme.BUSINESS -> {
                rule.onNodeWithContentDescription("Результат 50 процентов").assertIsDisplayed()
                rule.onNodeWithText("2 из 4 верно").assert(isHeading()).assert(isLiveRegionSelf)
            }
            DesignTheme.STUDIO -> {
                rule.onNodeWithText("Ассессмент завершён").assert(isHeading()).assert(isLiveRegionSelf)
                rule.onNodeWithContentDescription("2 из 4 правильных ответов").assertIsDisplayed()
                rule.onNodeWithContentDescription("2 верно, 2 неверно").assertIsDisplayed()
            }
            DesignTheme.SPRINT -> {
                rule.onNodeWithText("Есть над чем поработать").assert(isHeading()).assert(isLiveRegionSelf)
                rule.onNodeWithContentDescription("Результат 50 процентов", useUnmergedTree = true).assertIsDisplayed()
                rule.onNodeWithContentDescription("Верно 2 из 4", useUnmergedTree = true).assertIsDisplayed()
            }
        }
        rule.onNodeWithContentDescription("К статье").assertHasClickAction()
        rule.onRoot().tryPerformAccessibilityChecks()
        saveScreenshot("result-hero")
    }

    /** Главная темы в превью-обёртке: данные передаются готовыми, без ViewModel. */
    @Test
    fun employeeHomePassesAtf() {
        val home = EmployeeHome(
            contextLine = "Команда разработки · ИТ-департамент",
            skills = listOf(
                SkillItem(1, "Информатика", "Устройство компьютера и основы алгоритмов", null),
                SkillItem(2, "Базы данных", null, null),
            ),
            lastAttempt = LastAttempt("Ассессмент по теме статьи", 50.0, "2026-10-10T09:00:00Z"),
            emptyReason = null,
            streakDays = 5,
        )
        themed {
            val navigator = AppNavigator(rememberNavController())
            val state = LoadState.Ready(home)
            when (design) {
                DesignTheme.BUSINESS -> BusinessHome(WorkspaceRole.EMPLOYEE, "Анна", state, onRetry = {}, navigator = navigator)
                DesignTheme.STUDIO -> StudioHome(WorkspaceRole.EMPLOYEE, "Анна", state, onRetry = {}, navigator = navigator)
                DesignTheme.SPRINT -> SprintHome(WorkspaceRole.EMPLOYEE, "Анна", state, onRetry = {}, navigator = navigator)
            }
        }
        rule.onNodeWithText("Информатика").assertIsDisplayed()
        when (design) {
            DesignTheme.BUSINESS -> rule.onNodeWithText("Привет, Анна").assert(isHeading())
            DesignTheme.STUDIO -> {
                rule.onNodeWithText("Сегодня").assert(isHeading())
                rule.onNodeWithContentDescription("Профиль").assertHasClickAction()
                rule.onNodeWithContentDescription("50 процентов верно", useUnmergedTree = true).assertIsDisplayed()
            }
            DesignTheme.SPRINT -> {
                rule.onNodeWithText("Анна").assert(isHeading())
                rule.onNodeWithText("5 дней подряд").assertIsDisplayed()
                rule.onNodeWithContentDescription("Последний ассессмент: Ассессмент по теме статьи, 50 процентов верно").assertHasClickAction()
            }
        }
        rule.onRoot().tryPerformAccessibilityChecks()
        saveScreenshot("home")
    }

    @Test
    fun articleHeroTitleIsHeadingAndPassesAtf() {
        themed {
            Column(Modifier.padding(16.dp)) {
                ArticleHero(
                    PublicArticleDto(
                        id = 1, ordinal = 101, versionNumber = 1,
                        title = "Устройства персонального компьютера",
                        description = "Память, процессор и устройства ввода-вывода: из чего состоит компьютер.",
                    )
                )
            }
        }
        rule.onNodeWithText("Устройства персонального компьютера").assert(isHeading())
        // «Прочитать вслух»: в «Бизнесе» — кнопка с подписью, в «Студии» — кнопка-иконка.
        when (design) {
            DesignTheme.BUSINESS -> rule.onNodeWithText("Прочитать вслух").assertHasClickAction()
            DesignTheme.STUDIO, DesignTheme.SPRINT -> rule.onNodeWithContentDescription("Прочитать вслух").assertHasClickAction()
        }
        rule.onRoot().tryPerformAccessibilityChecks()
        saveScreenshot("article-hero")
    }

    @Test
    fun answerCardsKeepRolesInCardsStyle() {
        themed { AssessmentQuestions() }
        saveScreenshot("assessment-question-cards")
        rule.onNodeWithText("Клавиатура").performScrollTo().assert(roleIs(Role.Checkbox)).performClick().assertIsOn()
    }

    /** Снимок для визуальной проверки: /sdcard/Android/data/<пакет ассессментов>/files/screens/<name>.png. */
    private fun saveScreenshot(name: String) {
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = java.io.File(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "screens")
        dir.mkdirs()
        java.io.File(dir, "${design.name.lowercase()}-$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val isLiveRegionSelf = SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)

    // endregion

    // region заголовки экранов и сообщения о связи

    @Test
    fun screenTitleIsHeadingAndBackButtonIsLabelled() {
        themed { AppScreen(title = "Профиль", onBack = {}) { } }
        rule.onNodeWithText("Профиль").assert(isHeading())
        rule.onNodeWithContentDescription("Назад").assertHasClickAction()
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    /**
     * Кнопки шагов ассессмента при «Очень крупном» тексте. В теме с подписями прописными на экране «СЛЕДУЮЩИЙ ВОПРОС»,
     * а программа чтения с экрана получает исходный текст — иначе TalkBack может читать прописные по буквам.
     */
    @Test
    fun buttonLabelsKeepSpokenTextAtLargestText() {
        themed(textScale = 1.5f) {
            Column(Modifier.padding(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BusyButton("Назад", onClick = {}, outlined = true)
                    BusyButton("Следующий вопрос", onClick = {}, icon = Icons.AutoMirrored.Filled.ArrowForward, modifier = Modifier.weight(1f))
                }
                BusyButton("Завершить ассессмент", onClick = {}, accent = true, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
                AppOutlinedButton("Добавить файлы", onClick = {}, icon = Icons.Default.Add, modifier = Modifier.padding(top = 12.dp))
            }
        }
        listOf("Назад", "Следующий вопрос", "Завершить ассессмент", "Добавить файлы").forEach { label ->
            // substring: у кнопки со значком подпись в темах без прописных начинается с пробела-отступа.
            rule.onNodeWithText(label, substring = true).assertHasClickAction().assert(roleIs(Role.Button))
        }
        rule.onRoot().tryPerformAccessibilityChecks()
        saveScreenshot("buttons-largest-text")
    }

    /** Нижняя навигация в стиле темы: каждая вкладка названа для TalkBack и сообщает, выбрана ли она. */
    @Test
    fun navigationBarTabsAreLabelledAndSelectable() {
        val tabs = bottomTabsFor(WorkspaceRole.EMPLOYEE)
        themed {
            var selected by remember { mutableStateOf(0) }
            Column { AppNavigationBar(tabs, selected, onSelect = { selected = tabs.indexOf(it) }) }
        }
        val tab = { label: String -> hasText(label) or androidx.compose.ui.test.hasContentDescription(label) }
        tabs.forEach { rule.onNode(tab(it.label) and roleIs(Role.Tab)).assertIsDisplayed() }
        rule.onNode(tab("Главная") and roleIs(Role.Tab)).assertIsSelected()
        rule.onNode(tab("Профиль") and roleIs(Role.Tab)).assertIsNotSelected().performClick()
        rule.onNode(tab("Профиль") and roleIs(Role.Tab)).assertIsSelected()
        rule.onNode(tab("Главная") and roleIs(Role.Tab)).assertIsNotSelected()
        rule.onRoot().tryPerformAccessibilityChecks()
        saveScreenshot("nav-bar")
    }

    @Test
    fun floatingActionButtonIsLabelledButton() {
        themed {
            Column {
                AppFab("Тема", onClick = {}, accessibilityLabel = "Новая тема")
                AppFab("Добавить", onClick = {})
            }
        }
        rule.onNodeWithContentDescription("Новая тема")
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        rule.onNodeWithText("Добавить")
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        saveScreenshot("fab")
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun speechProblemIsExplainedWithAction() {
        val speaker = org.koin.core.context.GlobalContext.get().get<TextSpeaker>() as SilentSpeaker
        speaker.problem.value = SpeechProblem.NO_RUSSIAN_VOICE
        themed { SpeechProblemHost() }
        rule.onNodeWithText("Нет русского голоса").assertIsDisplayed()
        rule.onNodeWithText("Открыть настройки").assertHasClickAction()
        rule.onNodeWithText("Нет русского голоса").tryPerformAccessibilityChecks()
        rule.onNodeWithText("Закрыть").performClick()
        rule.waitForIdle()
        assertEquals(null, speaker.problem.value)
        rule.onNodeWithText("Нет русского голоса").assertDoesNotExist()
    }

    @Test
    fun offlineErrorIsAnnouncedWithClearText() {
        val network = NetworkStatus(FixedConnectivity(false), CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)) { false }
        themed(network = network) { ErrorState("Нет подключения к интернету", onRetry = {}) }
        rule.onNodeWithText("Нет подключения к интернету")
            .assertIsDisplayed()
            .assert(isHeading())
            .assert(hasAnyAncestor(isLiveRegion))
        rule.onNodeWithText("Повторить").assertHasClickAction()
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun networkBannerIsLiveRegion() {
        val network = NetworkStatus(FixedConnectivity(false), CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)) { false }
        themed(network = network) { NetworkBanner() }
        rule.onNode(hasText("Нет подключения к интернету") and hasAnyAncestor(isLiveRegion)).assertIsDisplayed()
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    // endregion

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithContentDescriptionCompat(label: String) =
        onAllNodes(androidx.compose.ui.test.hasContentDescription(label))
}

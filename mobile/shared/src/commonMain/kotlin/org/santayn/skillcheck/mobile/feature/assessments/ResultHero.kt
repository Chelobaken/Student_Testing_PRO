package org.santayn.skillcheck.mobile.feature.assessments

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.santayn.skillcheck.mobile.core.platform.LightStatusBarIcons
import org.santayn.skillcheck.mobile.core.ui.AppCard
import org.santayn.skillcheck.mobile.core.ui.AppIconButton
import org.santayn.skillcheck.mobile.core.ui.AppTheme
import org.santayn.skillcheck.mobile.core.ui.ScoreRing
import org.santayn.skillcheck.mobile.core.ui.design.Design
import org.santayn.skillcheck.mobile.core.ui.design.DesignTheme
import org.santayn.skillcheck.mobile.core.ui.design.StudioType
import org.santayn.skillcheck.mobile.core.util.formatNumber
import org.santayn.skillcheck.mobile.data.model.SubmitAttemptResponse

/** Доля верных ответов, 0..100. */
internal fun SubmitAttemptResponse.percent(): Double =
    if (totalCount == 0) 0.0 else correctCount * 100.0 / totalCount

/**
 * Шапка итога ассессмента. У каждой темы оформления своя (макеты, столбец «Результат»);
 * разбор ответов под ней общий (AssessmentResultScreen).
 */
@Composable
internal fun ResultHero(title: String, result: SubmitAttemptResponse, onBack: () -> Unit) {
    when (Design.tokens.theme) {
        DesignTheme.BUSINESS -> BusinessResultHero(title, result, onBack)
        DesignTheme.STUDIO -> StudioResultHero(title, result, onBack)
        DesignTheme.SPRINT -> SprintResultHero(title, result, onBack)
    }
}

/** «Бизнес»: синяя панель, кольцо процента зелёным, чипы с баллами. */
@Composable
private fun BusinessResultHero(title: String, result: SubmitAttemptResponse, onBack: () -> Unit) {
    LightStatusBarIcons()
    val brand = Design.brand
    val percent = result.percent()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(brand.hero)
            .statusBarsPadding()
            .padding(start = 8.dp, end = 20.dp, top = 4.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack,
                colors = IconButtonDefaults.iconButtonColors(containerColor = brand.heroChip, contentColor = brand.onHero),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "К статье")
            }
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = brand.onHeroMuted,
                maxLines = 1,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
        }
        ScoreRing(
            percent = percent,
            track = brand.heroChip,
            progress = brand.accent,
            label = "${formatNumber(percent)} %",
            textColor = brand.onHero,
        )
        Text(
            "${result.correctCount} из ${result.totalCount} верно",
            style = MaterialTheme.typography.headlineSmall,
            color = brand.onHero,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            result.score?.let { HeroResultChip("Баллы: ${formatNumber(it)}") }
            HeroResultChip("Ассессмент завершён")
        }
    }
}

/** «Студия»: без цветной панели — крупный заголовок на фоне и карточка с числом, полосой по вопросам и итогами. */
@Composable
private fun StudioResultHero(title: String, result: SubmitAttemptResponse, onBack: () -> Unit) {
    val wrongCount = (result.totalCount - result.correctCount).coerceAtLeast(0)
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 4.dp)) {
        AppIconButton(Icons.AutoMirrored.Filled.ArrowBack, "К статье", onClick = onBack)
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "Ассессмент завершён",
                style = StudioType.largeTitle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
            )
        }
        AppCard(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
            Column(Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // «2/4 правильных ответов» — одно сообщение для TalkBack.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = "${result.correctCount} из ${result.totalCount} правильных ответов"
                    },
                ) {
                    val big = MaterialTheme.typography.displayMedium.copy(
                        fontSize = 56.sp, lineHeight = 60.sp, fontWeight = FontWeight.Bold,
                    )
                    Row(Modifier.alignByBaseline()) {
                        Text(result.correctCount.toString(), style = big, modifier = Modifier.alignByBaseline())
                        Text(
                            "/${result.totalCount}",
                            style = big,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                    Text(
                        "правильных ответов",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
                QuestionSegments(result, wrongCount)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ResultFigure("Баллы", formatNumber(result.score), Modifier.weight(1f))
                    ResultFigure("Верно", "${formatNumber(result.percent())} %", Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * Полоса по вопросам: сегмент на вопрос. Порядок — как в разборе ответов; если разбора нет,
 * сначала верные, затем неверные (только соотношение).
 */
@Composable
private fun QuestionSegments(result: SubmitAttemptResponse, wrongCount: Int) {
    val flags = if (result.details.isNotEmpty()) {
        result.details.map { it.correct }
    } else {
        List(result.correctCount) { true } + List(wrongCount) { false }
    }
    if (flags.isEmpty()) return
    // Яркие success/danger на белом ниже 3:1 — берём «текстовые» оттенки.
    val right = AppTheme.status.successText
    val wrong = AppTheme.status.dangerText
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = "${result.correctCount} верно, $wrongCount неверно"
        },
        horizontalArrangement = Arrangement.spacedBy(if (flags.size > 40) 2.dp else 4.dp),
    ) {
        flags.forEach { correct ->
            Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(2.dp)).background(if (correct) right else wrong))
        }
    }
}

@Composable
private fun ResultFigure(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = StudioType.rowCaption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge)
    }
}

/**
 * «Спринт»: без панели — по центру название ассессмента, оценка результата словами и две «объёмные» плитки.
 * Слова «зачёт/незачёт» не используются: правил оценивания на клиенте нет.
 */
@Composable
private fun SprintResultHero(title: String, result: SubmitAttemptResponse, onBack: () -> Unit) {
    val percent = result.percent()
    val verdict = when {
        percent >= 90.0 -> "Отличный результат!"
        percent >= 60.0 -> "Хороший результат"
        percent > 0.0 -> "Есть над чем поработать"
        else -> "Попробуй ещё раз"
    }
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 4.dp)) {
        AppIconButton(Icons.AutoMirrored.Filled.ArrowBack, "К статье", onClick = onBack)
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                verdict,
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
            )
            Text(
                "${result.correctCount} из ${result.totalCount} верно" + (result.score?.let { " · баллы: ${formatNumber(it)}" } ?: ""),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ResultTile(
                value = "${formatNumber(percent)}%",
                label = "результат",
                spoken = "Результат ${formatNumber(percent)} процентов",
                color = Design.brand.accentOnSurface,
                modifier = Modifier.weight(1f),
            )
            ResultTile(
                value = "${result.correctCount}/${result.totalCount}",
                label = "верно",
                spoken = "Верно ${result.correctCount} из ${result.totalCount}",
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ResultTile(value: String, label: String, spoken: String, color: Color, modifier: Modifier = Modifier) {
    AppCard(modifier = modifier) {
        Column(Modifier.clearAndSetSemantics { contentDescription = spoken }) {
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold),
                color = color,
            )
            Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HeroResultChip(text: String) {
    Surface(color = Design.brand.heroChip, contentColor = Design.brand.onHero, shape = Design.tokens.chipShape) {
        Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

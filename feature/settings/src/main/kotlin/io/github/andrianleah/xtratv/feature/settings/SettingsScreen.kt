package io.github.andrianleah.xtratv.feature.settings

import kotlinx.coroutines.CompletableDeferred
import io.github.andrianleah.xtratv.core.designsystem.ConfirmDialog
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.andrianleah.xtratv.core.designsystem.TopNavigation
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.SettingsRoute
import io.github.andrianleah.xtratv.core.settings.ActionScope
import io.github.andrianleah.xtratv.core.settings.SettingsList
import io.github.andrianleah.xtratv.core.settings.SettingsSection
import io.github.andrianleah.xtratv.core.settings.SettingsStore

@Composable
fun SettingsScreen(actions: ActionScope, viewModel: SettingsViewModel = hiltViewModel()) {
    SettingsContent(viewModel.sections, viewModel.store, actions)
}

/**
 * Mockup "Settings — Chat": the sections on the left, the open one's rows on the right. Focusing a section opens it;
 * Right enters its rows, Left from any row returns to the open section (not to whichever section is nearest).
 */
@Composable
internal fun SettingsContent(sections: List<SettingsSection>, store: SettingsStore, actions: ActionScope) {
    val sorted = remember(sections) { sections.sortedBy { it.order } }
    var open by rememberSaveable { mutableIntStateOf(0) }
    val sectionFocus = remember(sorted.size) { List(sorted.size) { FocusRequester() } }
    val panelFirst = remember { FocusRequester() }
    val topNav = LocalTopNav.current
    // A question before something that cannot be undone (mockup "sign-out confirmation"), answered by the dialog below.
    val asking = remember { mutableStateOf<Question?>(null) }
    val asks = remember(actions) {
        object : ActionScope {
            override fun navigate(route: Any, clearBackStack: Boolean) = actions.navigate(route, clearBackStack)
            override suspend fun confirm(title: String, message: String, action: String): Boolean {
                val question = Question(title, message, action)
                asking.value = question
                return try {
                    question.answer.await()
                } finally {
                    asking.value = null
                }
            }
        }
    }
    Box(Modifier.fillMaxSize().background(XtraColors.Background)) {
        Text(stringResource(R.string.settings_title), style = XtraType.display(64), color = XtraColors.Text, modifier = Modifier.absoluteOffset(116.px, 84.px))
        if (topNav.items.isNotEmpty()) {
            TopNavigation(
                topNav.items, SettingsRoute, { topNav.navigate(it.route) }, Modifier.align(Alignment.TopEnd).padding(top = 92.px, end = 113.px),
                person = topNav.person, onPerson = topNav.onPerson,
            )
        }
        Column(
            Modifier.absoluteOffset(116.px, 240.px).width(420.px).onPreviewKeyEvent {
                it.type == KeyEventType.KeyDown && it.key == Key.DirectionRight && runCatching { panelFirst.requestFocus() }.isSuccess
            },
            verticalArrangement = Arrangement.spacedBy(8.px),
        ) {
            sorted.forEachIndexed { index, section ->
                SectionRow(section, open == index, Modifier.focusRequester(sectionFocus[index]).onFocusChanged { if (it.isFocused) open = index })
            }
        }
        sorted.getOrNull(open)?.let { section ->
            Column(
                Modifier
                    .absoluteOffset(600.px, 240.px)
                    .size(1204.px, 800.px)
                    .background(XtraColors.Surface, RoundedCornerShape(40.px))
                    .padding(horizontal = 48.px, vertical = 40.px)
                    .onPreviewKeyEvent {
                        it.type == KeyEventType.KeyDown && it.key == Key.DirectionLeft && runCatching { sectionFocus[open].requestFocus() }.isSuccess
                    },
                verticalArrangement = Arrangement.spacedBy(4.px),
            ) {
                Text(stringResource(section.title), style = XtraType.display(44), color = XtraColors.Text, modifier = Modifier.padding(bottom = 4.px))
                key(section.id) { SettingsList(section.items, store, asks, compact = false, Modifier.weight(1f), firstFocus = panelFirst) }
            }
        }
    }
    asking.value?.let { question ->
        ConfirmDialog(
            question.title, question.message, question.action,
            onConfirm = { question.answer.complete(true) },
            onCancel = {
                question.answer.complete(false)
                runCatching { panelFirst.requestFocus() }
            },
        )
    }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { sectionFocus.getOrNull(open)?.requestFocus() }
    }
}

/** A question a settings action asks before acting; [answer] is the viewer's. */
private class Question(val title: String, val message: String, val action: String) {
    val answer = CompletableDeferred<Boolean>()
}

/** Mockup "Sections": 420×76, radius 38, icon 30, label SemiBold 26; the open section on `#1E1E22`, focus light. */
@Composable
private fun SectionRow(section: SettingsSection, open: Boolean, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val content = when {
        focused -> XtraColors.OnLight
        open -> XtraColors.Text
        else -> XtraColors.Meta
    }
    Row(
        modifier
            .testTag("section-${section.id}")
            .fillMaxWidth()
            .height(76.px)
            .background(
                when {
                    focused -> XtraColors.Text
                    open -> XtraColors.IconCircle
                    else -> Color.Transparent
                },
                RoundedCornerShape(38.px),
            )
            .clickable(interactionSource = interaction, indication = null) { }
            .padding(horizontal = 28.px),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.px),
    ) {
        Icon(painterResource(section.icon), contentDescription = null, tint = content, modifier = Modifier.size(30.px))
        Text(stringResource(section.title), style = XtraType.label(26), color = content)
    }
}

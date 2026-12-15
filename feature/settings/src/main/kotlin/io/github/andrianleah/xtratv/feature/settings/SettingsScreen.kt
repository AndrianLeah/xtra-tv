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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.andrianleah.xtratv.core.designsystem.AccentTones
import io.github.andrianleah.xtratv.core.designsystem.TopNavigation
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.ownShape
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.SettingsRoute
import io.github.andrianleah.xtratv.core.settings.ActionScope
import io.github.andrianleah.xtratv.core.settings.SettingItem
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
            Modifier.absoluteOffset(116.px, 226.px).width(460.px).onPreviewKeyEvent {
                // Scrolled away, the first row cannot take the focus: Right then goes to the nearest one, as it would by itself.
                it.type == KeyEventType.KeyDown && it.key == Key.DirectionRight && panelFirst.requestFocus(FocusDirection.Enter)
            },
            verticalArrangement = Arrangement.spacedBy(16.px),
        ) {
            sorted.forEachIndexed { index, section ->
                SectionRow(section, index, open == index, Modifier.focusRequester(sectionFocus[index]).onFocusChanged { if (it.isFocused) open = index })
            }
        }
        sorted.getOrNull(open)?.let { section ->
            // A section with no headings of its own is one group under its name.
            val items = remember(section) { if (section.items.firstOrNull() is SettingItem.Heading) section.items else listOf(SettingItem.Heading(section.title)) + section.items }
            key(section.id) {
                SettingsList(
                    items, store, asks, compact = false,
                    Modifier.absoluteOffset(644.px, 200.px).size(1160.px, 880.px).onPreviewKeyEvent {
                        it.type == KeyEventType.KeyDown && it.key == Key.DirectionLeft && runCatching { sectionFocus[open].requestFocus() }.isSuccess
                    },
                    firstFocus = panelFirst, contentPadding = PaddingValues(top = 26.px, bottom = 80.px),
                )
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

/** Mockup "Sections": 460×92, the icon in a shape and a colour of its own; the open section on grey, focus light. */
@Composable
private fun SectionRow(section: SettingsSection, index: Int, open: Boolean, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val content = when {
        focused -> XtraColors.OnLight
        open -> XtraColors.Text
        else -> XtraColors.ChipText
    }
    Row(
        modifier
            .testTag("section-${section.id}")
            .fillMaxWidth()
            .height(92.px)
            .background(
                when {
                    focused -> XtraColors.Text
                    open -> XtraColors.GroupButton
                    else -> Color.Transparent
                },
                CircleShape,
            )
            .clickable(interactionSource = interaction, indication = null) { }
            .padding(start = 14.px, end = 28.px),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.px),
    ) {
        val colour = if (index == 0) AccentTones.shape else XtraColors.Several[index % XtraColors.Several.size]
        Box(Modifier.size(64.px).clip(ownShape(SectionShapes[index % SectionShapes.size])).background(colour), contentAlignment = Alignment.Center) {
            Icon(painterResource(section.icon), contentDescription = null, tint = XtraColors.OnLight, modifier = Modifier.size(32.px))
        }
        Text(stringResource(section.title), style = XtraType.label(28), color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Which of the shapes each section has, in order: none like its neighbour. */
private val SectionShapes = listOf(3, 1, 2, 0)

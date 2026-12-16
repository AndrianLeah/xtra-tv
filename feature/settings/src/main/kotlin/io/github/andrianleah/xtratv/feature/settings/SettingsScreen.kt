package io.github.andrianleah.xtratv.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import io.github.andrianleah.xtratv.core.designsystem.ConfirmDialog
import io.github.andrianleah.xtratv.core.designsystem.ScreenScaffold
import io.github.andrianleah.xtratv.core.designsystem.TopNavigation
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.ownShape
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.SettingsRoute
import io.github.andrianleah.xtratv.core.settings.ActionScope
import io.github.andrianleah.xtratv.core.settings.SettingItem
import io.github.andrianleah.xtratv.core.settings.SettingsList
import io.github.andrianleah.xtratv.core.settings.SettingsSection
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import kotlinx.coroutines.CompletableDeferred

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
    ScreenScaffold(
        title = { Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface) },
        navigation = {
            if (topNav.items.isNotEmpty()) {
                TopNavigation(topNav.items, SettingsRoute, { topNav.navigate(it.route) }, person = topNav.person, onPerson = topNav.onPerson)
            }
        },
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = XtraTheme.space.page)) {
            Column(
                Modifier.width(XtraTheme.size.sectionWidth).onPreviewKeyEvent {
                    // Scrolled away, the first row cannot take the focus: Right then goes to the nearest one, as it would by itself.
                    it.type == KeyEventType.KeyDown && it.key == Key.DirectionRight && panelFirst.requestFocus(FocusDirection.Enter)
                },
                verticalArrangement = Arrangement.spacedBy(XtraTheme.space.sectionGap),
            ) {
                sorted.forEachIndexed { index, section ->
                    SectionRow(section, open == index, Modifier.focusRequester(sectionFocus[index]).onFocusChanged { if (it.isFocused) open = index })
                }
            }
            Spacer(Modifier.width(XtraTheme.space.settingsGap))
            sorted.getOrNull(open)?.let { section ->
                // A section with no headings of its own is one group under its name.
                val items = remember(section) { if (section.items.firstOrNull() is SettingItem.Heading) section.items else listOf(SettingItem.Heading(section.title)) + section.items }
                key(section.id) {
                    SettingsList(
                        items, store, asks, compact = false,
                        Modifier.weight(1f).fillMaxHeight().onPreviewKeyEvent {
                            it.type == KeyEventType.KeyDown && it.key == Key.DirectionLeft && runCatching { sectionFocus[open].requestFocus() }.isSuccess
                        },
                        firstFocus = panelFirst, contentPadding = PaddingValues(bottom = XtraTheme.space.gridBottom),
                    )
                }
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

/**
 * Mockup "Sections": 460×92, the icon in a shape and a colour of its own (the design file's: [sectionColour]); the open
 * section on `secondary-container`, focus on the light pill.
 */
@Composable
private fun SectionRow(section: SettingsSection, open: Boolean, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    val size = XtraTheme.size
    val content = when {
        focused -> colors.inverseOnSurface
        open -> colors.onSurface
        else -> colors.onSecondaryContainer
    }
    Row(
        modifier
            .testTag("section-${section.id}")
            .fillMaxWidth()
            .height(size.sectionHeight)
            .background(
                when {
                    focused -> colors.inverseSurface
                    open -> colors.secondaryContainer
                    else -> Color.Transparent
                },
                CircleShape,
            )
            .clickable(interactionSource = interaction, indication = null) { }
            // The shape sits the same distance from the pill's top, bottom and start.
            .padding(start = (size.sectionHeight - size.pictureSmall) / 2, end = XtraTheme.space.sectionEnd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.sectionLabel),
    ) {
        Box(
            Modifier.size(size.pictureSmall).clip(ownShape(sectionShape(section.id))).background(sectionColour(section.id, colors.primary, XtraTheme.colors.people)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(section.icon), contentDescription = null, tint = colors.inverseOnSurface, modifier = Modifier.size(size.iconMedium))
        }
        Text(stringResource(section.title), style = MaterialTheme.typography.titleMedium, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * The colour of each section's shape, as the design file binds them (Settings — section focused): Chat the accent,
 * Account `people/1`, Language `people/0`, About `people/3`. A section the file does not draw takes the accent.
 */
internal fun sectionColour(id: String, primary: Color, people: List<Color>): Color = when (id) {
    "account" -> people[1]
    "language" -> people[0]
    "about" -> people[3]
    else -> primary
}

/** The shape of each section's icon, as the design file draws it: Chat Cookie4, Account Clover4, Language Sunny, About Cookie9. */
private fun sectionShape(id: String): Int = when (id) {
    "account" -> 1
    "language" -> 2
    "about" -> 0
    else -> 3
}

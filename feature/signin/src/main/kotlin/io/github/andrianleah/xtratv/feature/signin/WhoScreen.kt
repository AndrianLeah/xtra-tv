package io.github.andrianleah.xtratv.feature.signin

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.designsystem.AccentTones
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.designsystem.shapesOf
import io.github.andrianleah.xtratv.core.navigation.SignInRoute

/** "Who's watching?": at the start (where the start rule may go straight on), or from the top bar's picture. */
@Composable
fun WhoScreen(onEnter: () -> Unit, onSignIn: (SignInRoute) -> Unit, viewModel: WhoViewModel = hiltViewModel()) {
    val next = remember { viewModel.start() }
    LaunchedEffect(next) {
        when (next) {
            WhoNext.Enter -> onEnter()
            is WhoNext.SignIn -> onSignIn(next.route)
            null -> Unit
        }
    }
    if (next != null) return Box(Modifier.fillMaxSize().background(XtraColors.Background))
    val people by viewModel.all.collectAsStateWithLifecycle()
    WhoContent(
        people,
        focusId = remember { viewModel.focusId },
        canAdd = people.size < io.github.andrianleah.xtratv.core.accounts.MAX_PEOPLE,
        onChoose = { id ->
            when (val chosen = viewModel.choose(id)) {
                WhoNext.Enter -> onEnter()
                is WhoNext.SignIn -> onSignIn(chosen.route)
            }
        },
        onAdd = { onSignIn(SignInRoute(back = true)) },
    )
}

/**
 * Mockup "Who's watching? — a shape for each person": the last who watched has the focus (tinted container, soft glow,
 * a larger picture); a person Twitch refused is dimmed and marked "Sign in again"; Add while the TV has room. Shapes
 * and colours differ between the people of one TV, so they are told apart from the sofa.
 */
@Composable
internal fun WhoContent(people: List<Person>, focusId: String?, canAdd: Boolean, onChoose: (String) -> Unit, onAdd: () -> Unit) {
    val first = remember { FocusRequester() }
    val shapes = remember(people) { shapesOf(people.map { it.id }) }
    Box(Modifier.fillMaxSize().background(XtraColors.Background)) {
        Column(Modifier.fillMaxWidth().padding(top = 190.px), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.who_title), style = XtraType.display(80), color = XtraColors.Text)
            Row(Modifier.padding(top = 72.px), horizontalArrangement = Arrangement.spacedBy(20.px)) {
                people.forEachIndexed { index, person ->
                    val name = person.name()
                    Tile(
                        name, note = if (person.needsSignIn) stringResource(R.string.who_sign_in_again) else null, onClick = { onChoose(person.id) },
                        modifier = Modifier.testTag("person-${person.id}").let { if (person.id == focusId) it.focusRequester(first) else it },
                    ) {
                        Avatar(
                            name, person.pictureUrl, size = PICTURE, brand = XtraColors.Several[index % XtraColors.Several.size], shape = shapes.getValue(person.id),
                            modifier = Modifier.alpha(if (person.needsSignIn) 0.45f else 1f),
                        )
                    }
                }
                if (canAdd) {
                    Tile(stringResource(R.string.who_add), note = null, onAdd, Modifier.testTag("add").let { if (focusId == null) it.focusRequester(first) else it }) {
                        Box(Modifier.size(PICTURE.px).background(XtraColors.ButtonOnSurface, CircleShape), contentAlignment = Alignment.Center) {
                            Text("+", style = XtraType.display(96), color = XtraColors.ChipText)
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
}

/** One person, or Add: with focus the container shows and the [picture] springs to its full size. */
@Composable
private fun Tile(name: String, note: String?, onClick: () -> Unit, modifier: Modifier, picture: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val size by animateFloatAsState(if (focused) 1f else 0.82f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "picture")
    val shape = RoundedCornerShape(72.px)
    Column(
        modifier.size(320.px, 430.px)
            .then(if (focused) Modifier.shadow(28.px, shape, ambientColor = XtraColors.Accent, spotColor = XtraColors.Accent) else Modifier)
            .background(if (focused) AccentTones.container else Color.Transparent, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(top = 36.px),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(PICTURE.px).scale(size), contentAlignment = Alignment.Center) { picture() }
        Text(
            name, style = XtraType.label(34), color = if (focused) AccentTones.text else XtraColors.Meta,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 22.px).width(280.px),
        )
        if (note != null) Text(note, style = XtraType.body(22), color = XtraColors.Secondary, maxLines = 1)
    }
}

private const val PICTURE = 256

package io.github.andrianleah.xtratv.feature.signin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.designsystem.AccentTones
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.focusTones
import io.github.andrianleah.xtratv.core.designsystem.px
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
 * Mockups "Who's watching?": each person's picture and name, the last who watched focused (tinted container, soft glow,
 * the picture from a circle to a rounded square, as focused cards elsewhere); a person Twitch refused is dimmed and
 * marked "Sign in again"; Add while the TV has room.
 */
@Composable
internal fun WhoContent(people: List<Person>, focusId: String?, canAdd: Boolean, onChoose: (String) -> Unit, onAdd: () -> Unit) {
    val first = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().background(XtraColors.Background)) {
        Column(Modifier.fillMaxWidth().padding(top = 296.px), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.who_title), style = XtraType.display(64), color = XtraColors.Text)
            Spacer(Modifier.height(64.px))
            Row(horizontalArrangement = Arrangement.spacedBy(40.px)) {
                people.forEach { person ->
                    Tile(
                        name = person.name(),
                        pictureUrl = person.pictureUrl,
                        signInAgain = person.needsSignIn,
                        onClick = { onChoose(person.id) },
                        modifier = Modifier.testTag("person-${person.id}").let { if (person.id == focusId) it.focusRequester(first) else it },
                    )
                }
                if (canAdd) AddTile(onAdd, Modifier.testTag("add").let { if (focusId == null) it.focusRequester(first) else it })
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
}

@Composable
private fun Tile(name: String, pictureUrl: String?, signInAgain: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(48.px)
    Column(
        modifier.size(280.px, 340.px)
            .then(if (focused) Modifier.shadow(28.px, shape, ambientColor = XtraColors.Accent, spotColor = XtraColors.Accent) else Modifier)
            .background(if (focused) AccentTones.container else Color.Transparent, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(top = 36.px),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val picture = if (focused) RoundedCornerShape(64.px) else CircleShape
        Box(
            Modifier.size(200.px).alpha(if (signInAgain) 0.45f else 1f).clip(picture)
                .background(if (focused) AccentTones.shape else XtraColors.ButtonOnSurface),
            contentAlignment = Alignment.Center,
        ) {
            Text(name.take(1).uppercase(), style = XtraType.display(88), color = if (focused) AccentTones.onShape else XtraColors.Meta)
            if (pictureUrl != null) AsyncImage(pictureUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(26.px))
        Text(
            name, style = XtraType.label(30), color = if (focused) AccentTones.text else XtraColors.Meta,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.width(248.px),
        )
        if (signInAgain) Text(stringResource(R.string.who_sign_in_again), style = XtraType.body(22), color = XtraColors.Secondary, maxLines = 1)
    }
}

@Composable
private fun AddTile(onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(48.px)
    Column(
        modifier.size(280.px, 340.px)
            .background(if (focused) AccentTones.container else Color.Transparent, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(top = 36.px),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(200.px).background(XtraColors.Toolbar, CircleShape).border(BorderStroke(3.px, XtraColors.PastBadge), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("+", style = XtraType.body(110), color = if (focused) AccentTones.text else XtraColors.Meta)
        }
        Spacer(Modifier.height(26.px))
        Text(stringResource(R.string.who_add), style = XtraType.label(30), color = if (focused) AccentTones.text else XtraColors.Meta, maxLines = 1)
    }
}

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.toSize
import io.github.andrianleah.xtratv.core.model.FollowPhase
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Mockup component "Follow": Large on a channel page, beside Watch live; Icon, a round heart among the player's controls. */
enum class FollowButtonSize { Icon, Large }

/**
 * Follow's own button (mockups "Follow, state by state" and "Pressing the heart"). Not [followed], an empty heart on a
 * button's grey, the light pill with focus; [followed], a full heart on Follow's own red, never the accent, with a ring
 * when focused, and the Icon one turns from a circle into a cookie. [FollowPhase.Working] dims it while Twitch answers, but never a
 * burst: after a follow only once the burst has settled; it still takes the focus and the presses, which the state
 * ignores. [FollowPhase.Failed] offers to try again, in the grey. A follow from a press ([followed] and working at once) bursts
 * in full red: the round one becomes a burst on its way to the cookie, the heart pops and six little hearts fly out of
 * it, behind the round one and in front of the pill. Followed without working (Twitch's answer changed, from another
 * screen) only turns into the cookie. An unfollow turns back into the circle, and nothing moves when the button first
 * shows a state.
 */
@Composable
fun FollowButton(
    followed: Boolean,
    phase: FollowPhase,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: FollowButtonSize = FollowButtonSize.Large,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val failed = phase == FollowPhase.Failed
    val lit = followed && !failed
    val motion = rememberFollowMotion(followed, phase)
    val dimmed = phase == FollowPhase.Working && !motion.bursting
    val dim by animateFloatAsState(if (dimmed) XtraTheme.opacity.working else 1f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "working")
    val place = remember { HeartPlace() }
    val little = painterResource(R.drawable.ic_following)
    val red = XtraTheme.colors.follow
    val tint = remember(red) { ColorFilter.tint(red) }
    val shape = if (size == FollowButtonSize.Icon) motion.shape() else CircleShape
    val content = if (lit) XtraTheme.colors.onFollow else pillContent(focused)
    val label = stringResource(
        when {
            failed -> R.string.designsystem_follow_retry
            followed -> R.string.designsystem_following
            else -> R.string.designsystem_follow
        },
    )
    val icon = painterResource(
        when {
            failed -> R.drawable.ic_replay
            followed -> R.drawable.ic_following
            else -> R.drawable.ic_follow
        },
    )
    // The little hearts are drawn outside the dimmed layer, never cut by it: behind the round one, which they leave, and
    // in front of the pill, which they would not clear.
    val inFront = size == FollowButtonSize.Large
    val button = modifier
        .onPlaced { place.button = it }
        .drawWithContent {
            val flight = motion.flight.value
            val centre = if (flight < GONE) place.centre() else null
            if (centre != null && !inFront) drawHearts(centre, flight, little, tint)
            drawContent()
            if (centre != null && inFront) drawHearts(centre, flight, little, tint)
        }
        .clickable(interactionSource = interaction, indication = null, onClick = onClick)
        .graphicsLayer { alpha = dim }
        .background(if (lit) red else pillContainer(focused), shape)
        .then(if (lit && focused) Modifier.border(XtraTheme.size.focusRing, MaterialTheme.colorScheme.onSurface, shape) else Modifier)
    val heart = Modifier
        .onPlaced { place.heart = it }
        .size(XtraTheme.size.iconMedium)
        .graphicsLayer {
            val pop = motion.pop()
            scaleX = pop
            scaleY = pop
        }
    when (size) {
        FollowButtonSize.Icon -> Box(button.size(XtraTheme.size.controlRegular), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, modifier = heart, tint = content)
        }
        FollowButtonSize.Large -> Row(
            button.height(PillButtonSize.Large.height).padding(horizontal = PillButtonSize.Large.padding),
            horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.iconLabel, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = heart, tint = content)
            Text(label, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
        }
    }
}

/**
 * Mockup "Channel — unfollow": every unfollow asks first, with the channel's name; Cancel has the focus, Back cancels.
 * [body] says what leaving means: a channel's by default, a category's on its page.
 */
@Composable
fun UnfollowDialog(
    channelName: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    body: String = stringResource(R.string.designsystem_unfollow_body),
) = ConfirmDialog(
    title = stringResource(R.string.designsystem_unfollow_title, channelName),
    message = body,
    action = stringResource(R.string.designsystem_unfollow),
    onConfirm = onConfirm,
    onCancel = onCancel,
    modifier = modifier,
)

/** Where the stage of the press is: the circle, the burst, the cookie. */
private const val CIRCLE = 0f
private const val BURST = 1f
private const val COOKIE = 2f

/** The heart at the burst, 1.2 times its size (mockup "Pressing the heart"). */
private const val POP = 1.2f

/** The little hearts, 60° apart. */
private const val HEARTS = 6

/** Where the little hearts' flight is: out from the heart (0) to the burst circle's edge (1), then faded away (2). */
private const val AT_HEART = 0f
private const val OUT = 1f
private const val GONE = 2f

private val CircleToCookie by lazy { FilledMorph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided) }
private val CircleToBurst by lazy { FilledMorph(MaterialShapes.Circle, MaterialShapes.SoftBurst) }
private val BurstToCookie by lazy { FilledMorph(MaterialShapes.SoftBurst, MaterialShapes.Cookie9Sided) }

/** The button's motion: [stage] from the circle to the cookie, through the burst after a press; the little hearts' [flight]. */
private class FollowMotion(lit: Boolean) {
    val stage = Animatable(if (lit) COOKIE else CIRCLE)
    val flight = Animatable(GONE)

    /** Whether [stage] goes through the burst: chosen when it sets off from the circle or the cookie. */
    var throughBurst by mutableStateOf(false)

    /** From a press until the shape has settled into the cookie (the little hearts land before): never dimmed. */
    var bursting by mutableStateOf(false)

    fun shape(): Shape {
        val at = stage.value
        return when {
            !throughBurst -> fromCircle(CircleToCookie, (at - CIRCLE) / (COOKIE - CIRCLE))
            at < BURST -> fromCircle(CircleToBurst, (at - CIRCLE) / (BURST - CIRCLE))
            else -> BurstToCookie.shape((at - BURST) / (COOKIE - BURST))
        }
    }

    /** How big the heart is: 1, and [POP] at the burst. */
    fun pop(): Float {
        if (!throughBurst) return 1f
        val at = stage.value
        val towardBurst = if (at <= BURST) (at - CIRCLE) / (BURST - CIRCLE) else (COOKIE - at) / (COOKIE - BURST)
        return 1f + (POP - 1f) * towardBurst
    }
}

/**
 * What the button showed last: a press is a follow that it showed not followed, still working (a press shows followed
 * and working at once). Followed without working is Twitch's answer changing, from another screen: no press.
 */
private class Shown(var followed: Boolean)

@Composable
private fun rememberFollowMotion(followed: Boolean, phase: FollowPhase): FollowMotion {
    val failed = phase == FollowPhase.Failed
    val lit = followed && !failed
    val motion = remember { FollowMotion(lit) }
    val shown = remember { Shown(followed) }
    val press = lit && phase == FollowPhase.Working && !shown.followed
    SideEffect { shown.followed = followed }
    val springs = MaterialTheme.motionScheme
    val scope = rememberCoroutineScope()
    LaunchedEffect(followed, failed) {
        if (motion.stage.value == CIRCLE || motion.stage.value == COOKIE) motion.throughBurst = press
        if (press) {
            // Their own scope: a failure that comes back at once turns the shape back, the hearts still land.
            scope.launch {
                motion.flight.snapTo(AT_HEART)
                motion.flight.animateTo(OUT, springs.slowEffectsSpec())
                motion.flight.animateTo(GONE, springs.slowEffectsSpec())
            }
            motion.bursting = true
            try {
                motion.stage.animateTo(BURST, springs.defaultSpatialSpec())
                motion.stage.animateTo(COOKIE, springs.slowSpatialSpec())
            } finally {
                motion.bursting = false
            }
        } else {
            motion.stage.animateTo(if (lit) COOKIE else CIRCLE, springs.defaultSpatialSpec())
        }
    }
    return motion
}

/** Where the heart is in the button, for the little hearts to fly from. */
private class HeartPlace {
    var button: LayoutCoordinates? = null
    var heart: LayoutCoordinates? = null

    fun centre(): Offset? {
        val button = button?.takeIf { it.isAttached } ?: return null
        val heart = heart?.takeIf { it.isAttached } ?: return null
        return button.localPositionOf(heart, heart.size.toSize().center)
    }
}

/** The six little hearts ([painter], `icon/small`), [flight] of the way out from [centre] to the edge of `shape/burst`, then fading. */
private fun DrawScope.drawHearts(centre: Offset, flight: Float, painter: Painter, tint: ColorFilter) {
    val side = XtraTheme.size.iconSmall.toPx()
    val reach = (XtraTheme.size.shapeBurst / 2).toPx() * flight.coerceIn(AT_HEART, OUT)
    val alpha = (GONE - flight).coerceIn(0f, 1f)
    repeat(HEARTS) { i ->
        val angle = 2 * PI * i / HEARTS
        translate(centre.x + reach * cos(angle).toFloat() - side / 2, centre.y + reach * sin(angle).toFloat() - side / 2) {
            with(painter) { draw(Size(side, side), alpha, tint) }
        }
    }
}

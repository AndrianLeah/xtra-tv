package io.github.andrianleah.xtratv.feature.signin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.graphics.shapes.RoundedPolygon
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.accounts.MAX_PEOPLE
import io.github.andrianleah.xtratv.core.designsystem.ConfirmDialog
import io.github.andrianleah.xtratv.core.designsystem.FocusAfter
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.XtraMark
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.rememberTickingNow

/** Mockups "Sign in" and "Sign in · code expired": code and QR for twitch.tv/activate, no typing on the TV. */
@Composable
fun SignInScreen(onDone: () -> Unit, onBack: (() -> Unit)?, onRemoved: () -> Unit, viewModel: SignInViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state) { if (state == SignInState.Done) onDone() }
    // Opened to add a person: Back returns to where they came from. Otherwise there is nothing behind it.
    if (onBack != null) BackHandler(onBack = onBack)
    var confirming by remember { mutableStateOf(false) }
    val remove = remember { FocusRequester() }
    SignInContent(state, onNewCode = viewModel::newCode, onRemove = viewModel.personId?.let { { confirming = true } }, removeFocus = remove)
    FocusAfter(confirming, remove)
    if (confirming) {
        ConfirmDialog(
            title = stringResource(R.string.account_sign_out_title, viewModel.personName.orEmpty()),
            message = stringResource(R.string.account_sign_out_body),
            action = stringResource(R.string.account_sign_out),
            onConfirm = {
                confirming = false
                viewModel.remove()
                onRemoved()
            },
            onCancel = { confirming = false },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SignInContent(state: SignInState, onNewCode: () -> Unit, onRemove: (() -> Unit)? = null, removeFocus: FocusRequester = remember { FocusRequester() }) {
    val now by rememberTickingNow()
    val code = when (state) {
        is SignInState.Showing -> state.code
        is SignInState.Expired -> state.code
        else -> null
    }
    val problem = state is SignInState.Expired || state is SignInState.Failed
    val space = XtraTheme.space
    val size = XtraTheme.size
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(colors.background)) {
        XtraMark(size.mark, Modifier.absoluteOffset(space.page, space.signinMarkTop))
        Text(
            stringResource(R.string.signin_title), style = MaterialTheme.typography.displayLarge, color = colors.onSurface,
            modifier = Modifier.absoluteOffset(space.page, space.signinTitleTop),
        )
        Column(Modifier.absoluteOffset(space.page, space.signinStepsTop), verticalArrangement = Arrangement.spacedBy(space.signinStepsGap)) {
            Step(MaterialShapes.Cookie4Sided, "1", stringResource(R.string.signin_step_open))
            Step(MaterialShapes.Clover4Leaf, "2", stringResource(R.string.signin_step_enter))
        }
        CodeBoxes(code?.userCode, Modifier.absoluteOffset(space.page, space.signinCodeTop).alpha(if (problem) XtraTheme.opacity.codeFaded else 1f))
        val focus = remember { FocusRequester() }
        when (state) {
            SignInState.Requesting -> Waiting(stringResource(R.string.signin_requesting), null)
            is SignInState.Showing -> if (state.unreachable) {
                Waiting(stringResource(R.string.signin_unreachable), null)
            } else {
                Waiting(stringResource(R.string.signin_waiting), stringResource(R.string.signin_expires_in, formatDuration(state.expiresAtEpochSec - now.epochSecond)))
            }
            is SignInState.Expired -> Problem(stringResource(R.string.signin_expired), stringResource(R.string.signin_expired_body), stringResource(R.string.signin_new_code), onNewCode, focus)
            is SignInState.Failed -> when (state.why) {
                SignInProblem.NoCode -> Problem(stringResource(R.string.signin_failed), stringResource(R.string.signin_failed_body), stringResource(R.string.signin_retry), onNewCode, focus)
                SignInProblem.Refused -> Problem(stringResource(R.string.signin_refused), stringResource(R.string.signin_refused_body), stringResource(R.string.signin_new_code), onNewCode, focus)
                SignInProblem.Full -> Problem(
                    stringResource(R.string.signin_full), stringResource(R.string.signin_full_body, MAX_PEOPLE), stringResource(R.string.signin_new_code), onNewCode, focus,
                )
            }
            SignInState.Done -> Unit
        }
        // Mockup 6: a person who must sign in again can be taken off the TV instead (it asks first).
        if (onRemove != null) {
            PillButton(
                stringResource(R.string.signin_remove), onRemove,
                Modifier.absoluteOffset(space.page, if (problem) space.signinActionTop + size.controlRegular + space.iconLabel else space.signinRemoveTop).focusRequester(removeFocus),
                size = PillButtonSize.Compact,
            )
            // The only thing to press while the code shows, so it has the focus.
            LaunchedEffect(problem) { if (!problem) removeFocus.requestFocus() }
        }
        Column(Modifier.absoluteOffset(space.signinQrX, space.signinQrTop).width(size.qrColumn), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.testTag("qr-panel").size(size.qrPanel).alpha(if (problem || code == null) XtraTheme.opacity.qrFaded else 1f)
                    .background(XtraTheme.colors.onVideo, MaterialTheme.shapes.extraExtraLarge),
                contentAlignment = Alignment.Center,
            ) {
                if (code != null) QrCode(code.verificationUri, Modifier.size(size.qrCode))
            }
            Text(
                stringResource(R.string.signin_scan),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = space.signinScanGap).width(size.qrColumn),
            )
        }
    }
}

/** The code a letter to a box, in two groups as it is typed (mockup "Sign in — the code in boxes"); dots until it comes. */
@Composable
private fun CodeBoxes(code: String?, modifier: Modifier) {
    val letters = (code ?: "········").filter { it != '-' }
    val half = (letters.length + 1) / 2
    val said = code?.let(::grouped)
    val shapes = MaterialTheme.shapes
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.testTag("code").clearAndSetSemantics { if (said != null) contentDescription = said },
        horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.signinCodeGap),
    ) {
        letters.chunked(half).forEach { group ->
            Row(horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.group)) {
                group.forEachIndexed { index, letter ->
                    // Round at the group's ends, tight inside (the docs' `small`).
                    val start = if (index == 0) shapes.extraLarge.topStart else shapes.small.topStart
                    val end = if (index == group.lastIndex) shapes.extraLarge.topStart else shapes.small.topStart
                    Box(
                        Modifier.size(XtraTheme.size.codeWidth, XtraTheme.size.codeHeight)
                            .background(colors.primaryContainer, shapes.extraLarge.copy(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end)),
                        contentAlignment = Alignment.Center,
                    ) { Text(letter.toString(), style = MaterialTheme.typography.displayLarge, color = colors.onPrimaryContainer, maxLines = 1) }
                }
            }
        }
    }
}

/** Twitch's 8-letter codes read better as two groups: HXYF-NDSC. */
private fun grouped(code: String) = if (code.length == 8 && '-' !in code) code.take(4) + "-" + code.drop(4) else code

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Step(shape: RoundedPolygon, number: String, text: String) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.signinStepLabel), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(XtraTheme.size.pictureSmall).clip(shape.toShape()).background(colors.primaryContainer), contentAlignment = Alignment.Center) {
            Text(number, style = XtraTheme.type.initial(XtraTheme.size.pictureSmall), color = colors.onPrimaryContainer)
        }
        Text(text, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Waiting(line: String, detail: String?) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.absoluteOffset(XtraTheme.space.page, XtraTheme.space.signinStatusTop),
        horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.signinStatusGap), verticalAlignment = Alignment.CenterVertically,
    ) {
        LoadingIndicator(color = colors.primary, modifier = Modifier.size(XtraTheme.size.loadingSmall))
        Column(verticalArrangement = Arrangement.spacedBy(XtraTheme.space.signinLines)) {
            Text(line, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun Problem(title: String, body: String, action: String, onAction: () -> Unit, focus: FocusRequester) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.absoluteOffset(XtraTheme.space.page, XtraTheme.space.signinStatusTop), verticalArrangement = Arrangement.spacedBy(XtraTheme.space.signinLines)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
        Text(body, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
    PillButton(action, onAction, Modifier.absoluteOffset(XtraTheme.space.page, XtraTheme.space.signinActionTop).focusRequester(focus))
    LaunchedEffect(action) { focus.requestFocus() }
}

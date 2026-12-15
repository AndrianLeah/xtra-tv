package io.github.andrianleah.xtratv.feature.signin

import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.ConfirmDialog
import androidx.compose.runtime.mutableStateOf
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.graphics.shapes.RoundedPolygon
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.AccentTones
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraMark
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.px
import kotlinx.coroutines.delay

/** Mockups "Sign in" and "Sign in · code expired": code and QR for twitch.tv/activate, no typing on the TV. */
@Composable
fun SignInScreen(onDone: () -> Unit, onBack: (() -> Unit)?, onRemoved: () -> Unit, viewModel: SignInViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state) { if (state == SignInState.Done) onDone() }
    // Opened to add a person: Back returns to where they came from. Otherwise there is nothing behind it.
    if (onBack != null) BackHandler(onBack = onBack)
    var confirming by remember { mutableStateOf(false) }
    SignInContent(state, onNewCode = viewModel::newCode, onRetry = viewModel::retry, onRemove = viewModel.personId?.let { { confirming = true } })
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
internal fun SignInContent(state: SignInState, onNewCode: () -> Unit, onRetry: () -> Unit, onRemove: (() -> Unit)? = null) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    LaunchedEffect(Unit) { while (true) { delay(1_000); now = System.currentTimeMillis() / 1000 } }
    val code = when (state) {
        is SignInState.Showing -> state.code
        is SignInState.Expired -> state.code
        else -> null
    }
    val faded = state is SignInState.Expired || state == SignInState.Failed
    Box(Modifier.fillMaxSize().background(XtraColors.Background)) {
        XtraMark(120.px, Modifier.absoluteOffset(116.px, 96.px))
        Text(stringResource(R.string.signin_title), style = XtraType.display(84), color = XtraColors.Text, modifier = Modifier.absoluteOffset(116.px, 244.px))
        Column(Modifier.absoluteOffset(116.px, 384.px), verticalArrangement = Arrangement.spacedBy(18.px)) {
            Step(1, MaterialShapes.Cookie4Sided, stringResource(R.string.signin_step_open))
            Step(2, MaterialShapes.Clover4Leaf, stringResource(R.string.signin_step_enter))
        }
        CodeBoxes(code?.userCode, Modifier.absoluteOffset(116.px, 572.px).alpha(if (faded) 0.3f else 1f))
        val focus = remember { FocusRequester() }
        when (state) {
            SignInState.Requesting -> Waiting(stringResource(R.string.signin_requesting), null)
            is SignInState.Showing -> if (state.unreachable) {
                Waiting(stringResource(R.string.signin_unreachable), null)
            } else {
                Waiting(stringResource(R.string.signin_waiting), stringResource(R.string.signin_expires_in, countdown(now, state.expiresAtEpochSec)))
            }
            is SignInState.Expired -> Problem(stringResource(R.string.signin_expired), stringResource(R.string.signin_expired_body), stringResource(R.string.signin_new_code), onNewCode, focus)
            SignInState.Failed -> Problem(stringResource(R.string.signin_failed), stringResource(R.string.signin_failed_body), stringResource(R.string.signin_retry), onRetry, focus)
            SignInState.Done -> Unit
        }
        // Mockup 6: a person who must sign in again can be taken off the TV instead (it asks first).
        if (onRemove != null) {
            val problem = state is SignInState.Expired || state == SignInState.Failed
            val remove = remember { FocusRequester() }
            PillButton(
                stringResource(R.string.signin_remove), onRemove, Modifier.absoluteOffset(116.px, if (problem) 996.px else 912.px).focusRequester(remove),
                unfocusedColor = XtraColors.ButtonOnSurface, size = PillButtonSize.Compact,
            )
            // The only thing to press while the code shows, so it has the focus.
            LaunchedEffect(problem) { if (!problem) runCatching { remove.requestFocus() } }
        }
        Box(
            Modifier.absoluteOffset(1264.px, 250.px).size(540.px).alpha(if (faded || code == null) 0.12f else 1f)
                .background(Color.White, RoundedCornerShape(72.px)),
            contentAlignment = Alignment.Center,
        ) {
            if (code != null) QrCode(code.verificationUri, Modifier.size(400.px))
        }
        Text(
            stringResource(R.string.signin_scan),
            style = XtraType.body(26),
            color = XtraColors.Secondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.absoluteOffset(1264.px, 820.px).width(540.px),
        )
    }
}

/** The code a letter to a box, in two groups as it is typed (mockup "Sign in — the code in boxes"); dots until it comes. */
@Composable
private fun CodeBoxes(code: String?, modifier: Modifier) {
    val letters = (code ?: "········").filter { it != '-' }
    val half = (letters.length + 1) / 2
    val said = code?.let(::grouped)
    Row(
        modifier.testTag("code").clearAndSetSemantics { if (said != null) contentDescription = said },
        horizontalArrangement = Arrangement.spacedBy(34.px),
    ) {
        letters.chunked(half).forEach { group ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.px)) {
                group.forEachIndexed { index, letter ->
                    val left = if (index == 0) 40.px else 12.px
                    val right = if (index == group.lastIndex) 40.px else 12.px
                    Box(
                        Modifier.size(110.px, 150.px).background(AccentTones.container, RoundedCornerShape(topStart = left, bottomStart = left, topEnd = right, bottomEnd = right)),
                        contentAlignment = Alignment.Center,
                    ) { Text(letter.toString(), style = XtraType.display(84), color = AccentTones.text, maxLines = 1) }
                }
            }
        }
    }
}

/** Twitch's 8-letter codes read better as two groups: HXYF-NDSC. */
private fun grouped(code: String) = if (code.length == 8 && '-' !in code) code.take(4) + "-" + code.drop(4) else code

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Step(number: Int, shape: RoundedPolygon, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(20.px), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(64.px).clip(shape.toShape()).background(AccentTones.container), contentAlignment = Alignment.Center) {
            Text(number.toString(), style = XtraType.display(30), color = AccentTones.text)
        }
        Text(text, style = XtraType.body(30), color = XtraColors.Text)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Waiting(line: String, detail: String?) {
    Row(Modifier.absoluteOffset(116.px, 800.px), horizontalArrangement = Arrangement.spacedBy(22.px), verticalAlignment = Alignment.CenterVertically) {
        LoadingIndicator(color = AccentTones.shape, modifier = Modifier.size(72.px))
        Column(verticalArrangement = Arrangement.spacedBy(4.px)) {
            Text(line, style = XtraType.body(26), color = XtraColors.Text)
            if (detail != null) Text(detail, style = XtraType.body(22), color = XtraColors.Secondary)
        }
    }
}

@Composable
private fun Problem(title: String, body: String, action: String, onAction: () -> Unit, focus: FocusRequester) {
    Column(Modifier.absoluteOffset(116.px, 800.px), verticalArrangement = Arrangement.spacedBy(4.px)) {
        Text(title, style = XtraType.body(26), color = XtraColors.Text)
        Text(body, style = XtraType.body(22), color = XtraColors.Secondary)
    }
    PillButton(action, onAction, Modifier.absoluteOffset(116.px, 900.px).focusRequester(focus))
    LaunchedEffect(action) { focus.requestFocus() }
}

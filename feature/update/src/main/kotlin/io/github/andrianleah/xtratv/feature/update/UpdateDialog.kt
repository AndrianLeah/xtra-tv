package io.github.andrianleah.xtratv.feature.update

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogWindowProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.AccentTones
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.update.Release
import io.github.andrianleah.xtratv.core.update.Version
import java.util.Locale
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.designsystem.WavyBar

private val NotesColor = Color(0xFFC8C8D0)
private val ErrorColor = Color(0xFFFF5A6E)

@Composable
fun UpdateDialog(onClose: () -> Unit, viewModel: UpdateViewModel = hiltViewModel()) {
    val release = viewModel.release
    if (release == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val settings = remember { viewModel.permissionSettings() }
    LifecycleResumeEffect(viewModel) {
        viewModel.permissionMayHaveChanged()
        onPauseOrDispose { }
    }
    // The dialog draws its own scrim (85 %, as the mockups): no window dim on top of it.
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect { window?.setDimAmount(0f) }
    UpdateDialogContent(
        ui, release, viewModel.installedVersion, canOpenSettings = settings != null,
        onUpdate = viewModel::update,
        onLater = {
            viewModel.later()
            onClose()
        },
        onRetry = viewModel::retry,
        onOpenSettings = { settings?.let { context.startActivity(it) } },
    )
}

/** Mockups "Update available", "Update — downloading" (Material 3 Expressive) and "Update — download failed". */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun UpdateDialogContent(
    ui: UpdateUi,
    release: Release,
    installed: Version,
    canOpenSettings: Boolean,
    onUpdate: () -> Unit,
    onLater: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val first = remember { FocusRequester() }
    val title = when (ui) {
        is UpdateUi.DownloadFailed -> R.string.update_failed_title
        UpdateUi.NeedsPermission -> R.string.update_permission_title
        UpdateUi.InstallFailed -> R.string.update_install_failed_title
        else -> R.string.update_title
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f))) {
        Column(Modifier.align(Alignment.Center).width(920.px).background(XtraColors.Toolbar, RoundedCornerShape(64.px)).padding(60.px)) {
            Box(Modifier.size(136.px).clip(MaterialShapes.Cookie12Sided.toShape()).background(AccentTones.shape), contentAlignment = Alignment.Center) {
                Icon(painterResource(DesignR.drawable.ic_download), contentDescription = null, tint = AccentTones.onShape, modifier = Modifier.size(60.px))
            }
            Text(stringResource(title), style = XtraType.display(56), color = XtraColors.Text, modifier = Modifier.padding(top = 28.px))
            Text(
                stringResource(R.string.update_versions, release.version.toString(), installed.toString()),
                style = XtraType.body(26), color = XtraColors.Secondary, modifier = Modifier.padding(top = 8.px),
            )
            when (ui) {
                UpdateUi.NeedsPermission -> Body(stringResource(R.string.update_permission_body))
                UpdateUi.InstallFailed -> Body(stringResource(R.string.update_install_failed_body))
                else -> Column(Modifier.padding(top = 28.px), verticalArrangement = Arrangement.spacedBy(10.px)) {
                    release.notes.forEach { Text("•  $it", style = XtraType.body(24), color = NotesColor) }
                }
            }
            when (ui) {
                is UpdateUi.Offer -> Buttons(stringResource(R.string.update_update) to onUpdate, stringResource(R.string.update_later) to onLater, first)
                is UpdateUi.Downloading -> {
                    // The bar takes the focus Update had: a second press on it must not land on Cancel.
                    Progress(ui.bytes, ui.total, moving = true, Modifier.focusRequester(first).focusable())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Note(stringResource(R.string.update_downloading, megabytes(ui.bytes, locale), megabytes(ui.total, locale)), XtraColors.Meta)
                        Text(percent(ui.bytes, ui.total), style = XtraType.display(40), color = XtraColors.Text, modifier = Modifier.padding(top = 14.px))
                    }
                    PillButton(stringResource(DesignR.string.designsystem_cancel), onLater, Modifier.padding(top = 28.px), unfocusedColor = XtraColors.ButtonOnSurface)
                }
                is UpdateUi.DownloadFailed -> {
                    Progress(ui.bytes, ui.total, moving = false)
                    Note(stringResource(R.string.update_failed_body, megabytes(ui.bytes, locale), megabytes(ui.total, locale)), ErrorColor)
                    Buttons(stringResource(R.string.update_retry) to onRetry, stringResource(R.string.update_later) to onLater, first)
                }
                UpdateUi.NeedsPermission -> Buttons(
                    stringResource(R.string.update_open_settings).takeIf { canOpenSettings }?.let { it to onOpenSettings },
                    stringResource(R.string.update_later) to onLater, first,
                )
                UpdateUi.Installing -> {
                    Progress(1, 1, moving = true, Modifier.focusRequester(first).focusable())
                    Note(stringResource(R.string.update_installing), XtraColors.Meta)
                }
                UpdateUi.InstallFailed -> Buttons(stringResource(R.string.update_retry) to onRetry, stringResource(R.string.update_later) to onLater, first)
            }
        }
    }
    LaunchedEffect(ui::class) { runCatching { first.requestFocus() } }
}

@Composable
private fun Body(text: String) {
    Text(text, style = XtraType.body(24), color = NotesColor, modifier = Modifier.padding(top = 28.px))
}

@Composable
private fun Note(text: String, color: Color) {
    Text(text, style = XtraType.body(22), color = color, modifier = Modifier.padding(top = 14.px))
}

@Composable
private fun Progress(bytes: Long, total: Long, moving: Boolean, modifier: Modifier = Modifier) {
    val fraction = fraction(bytes, total)
    WavyBar({ fraction }, moving, modifier.padding(top = 32.px).fillMaxWidth().height(32.px), flowing = moving)
}

private fun fraction(bytes: Long, total: Long): Float = if (total > 0) (bytes.toFloat() / total).coerceIn(0f, 1f) else 0f

private fun percent(bytes: Long, total: Long): String = "${(fraction(bytes, total) * 100).toInt()}%"

/** The focused button first; [primary] may be missing (no settings screen to open), then the other takes focus. */
@Composable
private fun Buttons(primary: Pair<String, () -> Unit>?, secondary: Pair<String, () -> Unit>, first: FocusRequester) {
    Row(Modifier.padding(top = 28.px), horizontalArrangement = Arrangement.spacedBy(16.px)) {
        if (primary != null) PillButton(primary.first, primary.second, Modifier.focusRequester(first))
        PillButton(
            secondary.first, secondary.second,
            if (primary == null) Modifier.focusRequester(first) else Modifier,
            unfocusedColor = XtraColors.ButtonOnSurface,
        )
    }
}

/** 9.4 (MB as the mockups count them: 1 048 576 bytes). */
private fun megabytes(bytes: Long, locale: Locale): String = String.format(locale, "%.1f", bytes / 1_048_576.0)

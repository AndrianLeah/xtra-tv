package io.github.andrianleah.xtratv.feature.update

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogWindowProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.DialogCard
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.WavyBar
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.formatPercent
import io.github.andrianleah.xtratv.core.update.Release
import io.github.andrianleah.xtratv.core.update.Version
import java.util.Locale
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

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
    val colors = MaterialTheme.colorScheme
    DialogCard(
        stringResource(title),
        icon = DesignR.drawable.ic_download,
        body = {
            Column(verticalArrangement = Arrangement.spacedBy(XtraTheme.space.dialogGap)) {
                Text(
                    stringResource(R.string.update_versions, release.version.toString(), installed.toString()),
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                )
                when (ui) {
                    UpdateUi.NeedsPermission -> Body(stringResource(R.string.update_permission_body))
                    UpdateUi.InstallFailed -> Body(stringResource(R.string.update_install_failed_body))
                    else -> Column(verticalArrangement = Arrangement.spacedBy(XtraTheme.space.group)) {
                        release.notes.forEach { Bullet(it) }
                    }
                }
                when (ui) {
                    is UpdateUi.Downloading -> {
                        // The bar takes the focus Update had: a second press on it must not land on Cancel.
                        Progress(ui.bytes, ui.total, moving = true, Modifier.focusRequester(first).focusable())
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Note(stringResource(R.string.update_downloading, megabytes(ui.bytes, locale), megabytes(ui.total, locale)), XtraTheme.colors.onSurfaceMeta)
                            Text(percent(ui.bytes, ui.total, locale), style = XtraTheme.type.numeral, color = colors.onSurface)
                        }
                    }
                    is UpdateUi.DownloadFailed -> {
                        Progress(ui.bytes, ui.total, moving = false)
                        Note(stringResource(R.string.update_failed_body, megabytes(ui.bytes, locale), megabytes(ui.total, locale)), colors.error)
                    }
                    UpdateUi.Installing -> {
                        Progress(1, 1, moving = true, Modifier.focusRequester(first).focusable())
                        Note(stringResource(R.string.update_installing), XtraTheme.colors.onSurfaceMeta)
                    }
                    else -> Unit
                }
            }
        },
        actions = if (ui == UpdateUi.Installing) null else {
            {
            when (ui) {
                UpdateUi.Offer -> Buttons(stringResource(R.string.update_update) to onUpdate, stringResource(R.string.update_later) to onLater, first)
                is UpdateUi.Downloading -> PillButton(stringResource(DesignR.string.designsystem_cancel), onLater)
                is UpdateUi.DownloadFailed -> Buttons(stringResource(R.string.update_retry) to onRetry, stringResource(R.string.update_later) to onLater, first)
                UpdateUi.NeedsPermission -> Buttons(
                    stringResource(R.string.update_open_settings).takeIf { canOpenSettings }?.let { it to onOpenSettings },
                    stringResource(R.string.update_later) to onLater, first,
                )
                UpdateUi.Installing, UpdateUi.NoRelease -> Unit
                UpdateUi.InstallFailed -> Buttons(stringResource(R.string.update_retry) to onRetry, stringResource(R.string.update_later) to onLater, first)
            }
            }
        },
    )
    LaunchedEffect(ui::class) { first.requestFocus() }
}

@Composable
private fun Body(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
}

/** A note: a bullet and its text side by side, so a line that wraps starts under the text, not under the bullet, at any width of bullet or font. */
@Composable
private fun Bullet(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.iconLabel)) {
        Text("•", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
        Body(text, Modifier.weight(1f))
    }
}

@Composable
private fun Note(text: String, color: Color) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color)
}

@Composable
private fun Progress(bytes: Long, total: Long, moving: Boolean, modifier: Modifier = Modifier) {
    val fraction = fraction(bytes, total)
    WavyBar({ fraction }, moving, modifier.fillMaxWidth().height(XtraTheme.size.waveHeight), flowing = moving)
}

private fun fraction(bytes: Long, total: Long): Float = if (total > 0) (bytes.toFloat() / total).coerceIn(0f, 1f) else 0f

/** Cut, not rounded: a download says 100 only when it is all there. */
private fun percent(bytes: Long, total: Long, locale: Locale): String = formatPercent((fraction(bytes, total) * 100).toInt(), locale)

/** The focused button first; [primary] may be missing (no settings screen to open), then the other takes focus. */
@Composable
private fun Buttons(primary: Pair<String, () -> Unit>?, secondary: Pair<String, () -> Unit>, first: FocusRequester) {
    if (primary != null) PillButton(primary.first, primary.second, Modifier.focusRequester(first))
    PillButton(
        secondary.first, secondary.second,
        if (primary == null) Modifier.focusRequester(first) else Modifier,
    )
}

/** 9.4 (MB as the mockups count them: 1 048 576 bytes). */
private fun megabytes(bytes: Long, locale: Locale): String = String.format(locale, "%.1f", bytes / 1_048_576.0)

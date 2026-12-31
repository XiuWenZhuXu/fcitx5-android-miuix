/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.ui.main.settings.behavior

import android.os.Build
import android.os.Bundle
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.daemon.FcitxDaemon
import org.fcitx.fcitx5.android.data.UserDataManager
import org.fcitx.fcitx5.android.data.prefs.AppPrefs
import org.fcitx.fcitx5.android.ui.common.withLoadingDialog
import org.fcitx.fcitx5.android.ui.main.MainViewModel
import org.fcitx.fcitx5.android.ui.main.settings.miuix.DialogActionButtons
import org.fcitx.fcitx5.android.ui.main.settings.miuix.MiuixManagedPreferenceFragment
import org.fcitx.fcitx5.android.ui.main.settings.miuix.SettingsGroup
import org.fcitx.fcitx5.android.utils.AppUtil
import org.fcitx.fcitx5.android.utils.buildDocumentsProviderIntent
import org.fcitx.fcitx5.android.utils.buildPrimaryStorageIntent
import org.fcitx.fcitx5.android.utils.formatDateTime
import org.fcitx.fcitx5.android.utils.importErrorDialog
import org.fcitx.fcitx5.android.utils.iso8601UTCDateTime
import org.fcitx.fcitx5.android.utils.queryFileName
import org.fcitx.fcitx5.android.utils.toast
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference

class AdvancedSettingsFragment : MiuixManagedPreferenceFragment(
    AppPrefs.getInstance().advanced,
    R.string.advanced,
) {

    private val viewModel: MainViewModel by activityViewModels()

    private var exportTimestamp = System.currentTimeMillis()

    private lateinit var exportLauncher: ActivityResultLauncher<String>

    private lateinit var importLauncher: ActivityResultLauncher<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        importLauncher =
            registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                if (uri == null) return@registerForActivityResult
                val ctx = requireContext()
                val cr = ctx.contentResolver
                lifecycleScope.withLoadingDialog(ctx) {
                    val name = cr.queryFileName(uri) ?: return@withLoadingDialog
                    if (!name.endsWith(".zip")) {
                        ctx.importErrorDialog(R.string.exception_user_data_filename, name)
                        return@withLoadingDialog
                    }
                    try {
                        // stop fcitx before overwriting files
                        FcitxDaemon.stopFcitx()
                        val metadata = withContext(Dispatchers.IO) {
                            val inputStream = cr.openInputStream(uri)!!
                            UserDataManager.import(inputStream).getOrThrow()
                        }
                        AppUtil.showRestartNotification(ctx)
                        val exportTime = formatDateTime(metadata.exportTime)
                        ctx.toast(getString(R.string.user_data_imported, exportTime))
                        // delay exit to ensure Notification and Toast has been created
                        lifecycleScope.launch {
                            delay(400L)
                            AppUtil.exit()
                        }
                    } catch (e: Exception) {
                        // restart fcitx in case importing failed
                        FcitxDaemon.startFcitx()
                        ctx.importErrorDialog(e)
                    }
                }
            }
        exportLauncher =
            registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
                if (uri == null) return@registerForActivityResult
                val ctx = requireContext()
                lifecycleScope.withLoadingDialog(ctx) {
                    try {
                        withContext(Dispatchers.IO) {
                            val outputStream = ctx.contentResolver.openOutputStream(uri)!!
                            UserDataManager.export(outputStream, exportTimestamp).getOrThrow()
                        }
                    } catch (e: CancellationException) {
                        // allow coroutine cancellation
                        throw e
                    } catch (e: Exception) {
                        ctx.toast(e)
                    }
                }
            }
    }

    override val extraContent: @Composable () -> Unit = {
        AdvancedExtraContent()
    }

    @Composable
    private fun AdvancedExtraContent() {
        val ctx = LocalContext.current
        var showImportDialog by remember { mutableStateOf(false) }
        SettingsGroup {
            Box(
                modifier = Modifier.combinedClickable(
                    onClick = {
                        try {
                            ctx.startActivity(buildDocumentsProviderIntent())
                        } catch (e: Exception) {
                            ctx.toast(e)
                        }
                    },
                    onLongClick = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        {
                            try {
                                ctx.startActivity(buildPrimaryStorageIntent())
                            } catch (e: Exception) {
                                ctx.toast(e)
                            }
                        }
                    } else {
                        null
                    },
                )
            ) {
                ArrowPreference(
                    title = stringResource(R.string.browse_user_data_dir),
                    onClick = null,
                )
            }
            ArrowPreference(
                title = stringResource(R.string.export_user_data),
                onClick = {
                    lifecycleScope.withLoadingDialog(ctx) {
                        viewModel.fcitx.runOnReady {
                            save()
                        }
                        exportTimestamp = System.currentTimeMillis()
                        exportLauncher.launch("fcitx5-android_${iso8601UTCDateTime(exportTimestamp)}.zip")
                    }
                },
            )
            ArrowPreference(
                title = stringResource(R.string.import_user_data),
                onClick = { showImportDialog = true },
            )
        }
        OverlayDialog(
            show = showImportDialog,
            title = stringResource(R.string.import_user_data),
            summary = stringResource(R.string.confirm_import_user_data),
            onDismissRequest = { showImportDialog = false },
        ) {
            DialogActionButtons(
                onConfirm = {
                    showImportDialog = false
                    importLauncher.launch("application/zip")
                },
                onDismiss = { showImportDialog = false },
            )
        }
    }
}

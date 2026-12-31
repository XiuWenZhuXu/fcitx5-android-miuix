/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.ui.main

import android.os.Bundle
import android.os.Debug
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.data.DataManager
import org.fcitx.fcitx5.android.daemon.FcitxDaemon
import org.fcitx.fcitx5.android.data.clipboard.ClipboardManager
import org.fcitx.fcitx5.android.data.prefs.AppPrefs
import org.fcitx.fcitx5.android.data.prefs.ManagedPreferenceProvider
import org.fcitx.fcitx5.android.ui.main.settings.miuix.DialogActionButtons
import org.fcitx.fcitx5.android.ui.main.settings.miuix.MiuixSettingsPage
import org.fcitx.fcitx5.android.ui.main.settings.miuix.SettingsGroup
import org.fcitx.fcitx5.android.ui.main.settings.miuix.SettingsLazyColumn
import org.fcitx.fcitx5.android.utils.iso8601UTCDateTime
import org.fcitx.fcitx5.android.utils.setupForest
import org.fcitx.fcitx5.android.utils.startActivity
import org.fcitx.fcitx5.android.utils.toast
import timber.log.Timber
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import java.io.File

class DeveloperFragment : Fragment() {

    private lateinit var hprofFile: File
    private lateinit var launcher: ActivityResultLauncher<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        launcher = registerForActivityResult(CreateDocument("application/octet-stream")) { uri ->
            if (uri == null) {
                hprofFile.delete()
                return@registerForActivityResult
            }
            val ctx = requireContext()
            lifecycleScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        ctx.contentResolver.openOutputStream(uri)!!.use { o ->
                            hprofFile.inputStream().use { i -> i.copyTo(o) }
                        }
                    }
                } catch (e: Exception) {
                    ctx.toast(e)
                } finally {
                    withContext(NonCancellable) {
                        withContext(Dispatchers.IO) {
                            hprofFile.delete()
                        }
                    }
                }
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val fragment = this
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { DeveloperScreen(fragment) }
        }
    }

    private enum class ConfirmDialog { Restart, DeleteData, ClearClipboard }

    @Composable
    private fun DeveloperScreen(fragment: DeveloperFragment) {
        val context = LocalContext.current
        val prefs = remember { AppPrefs.getInstance().internal }
        var version by remember { mutableIntStateOf(0) }
        DisposableEffect(prefs) {
            val listener = ManagedPreferenceProvider.OnChangeListener { version++ }
            prefs.registerOnChangeListener(listener)
            onDispose { prefs.unregisterOnChangeListener(listener) }
        }
        var dialog by remember { mutableStateOf<ConfirmDialog?>(null) }
        // read the state so preference changes recompose the switches below
        @Suppress("UNUSED_VARIABLE")
        val observedVersion = version

        MiuixSettingsPage(
            title = stringResource(R.string.developer),
            onBack = { fragment.findNavController().popBackStack() },
        ) { padding ->
            SettingsLazyColumn(padding) {
                item(key = "developer") {
                    SettingsGroup {
                        ArrowPreference(
                            title = stringResource(R.string.real_time_logs),
                            onClick = { context.startActivity<LogActivity>() },
                        )
                        SwitchPreference(
                            checked = prefs.verboseLog.getValue(),
                            onCheckedChange = { newValue ->
                                prefs.verboseLog.setValue(newValue)
                                prefs.fireChange(prefs.verboseLog.key)
                                Timber.setupForest(newValue)
                                FcitxDaemon.getFirstConnectionOrNull()?.runIfReady {
                                    setLogRule(newValue)
                                }
                            },
                            title = stringResource(R.string.verbose_log),
                        )
                        SwitchPreference(
                            checked = prefs.editorInfoInspector.getValue(),
                            onCheckedChange = { newValue ->
                                prefs.editorInfoInspector.setValue(newValue)
                                prefs.fireChange(prefs.editorInfoInspector.key)
                            },
                            title = stringResource(R.string.editor_info_inspector),
                        )
                        ArrowPreference(
                            title = stringResource(R.string.restart_fcitx_instance),
                            onClick = { dialog = ConfirmDialog.Restart },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.delete_and_sync_data),
                            onClick = { dialog = ConfirmDialog.DeleteData },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.clear_clb_db),
                            onClick = { dialog = ConfirmDialog.ClearClipboard },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.capture_heap_dump),
                            onClick = {
                                val fileName = "${context.packageName}_${iso8601UTCDateTime()}.hprof"
                                hprofFile = context.cacheDir.resolve(fileName)
                                System.gc()
                                Debug.dumpHprofData(hprofFile.absolutePath)
                                launcher.launch(fileName)
                            },
                        )
                    }
                }
            }
            OverlayDialog(
                show = dialog != null,
                title = when (dialog) {
                    ConfirmDialog.Restart -> stringResource(R.string.restart_fcitx_instance)
                    ConfirmDialog.DeleteData -> stringResource(R.string.delete_and_sync_data)
                    ConfirmDialog.ClearClipboard -> stringResource(R.string.clear_clb_db)
                    null -> ""
                },
                summary = when (dialog) {
                    ConfirmDialog.Restart -> stringResource(R.string.restart_fcitx_instance_confirm)
                    ConfirmDialog.DeleteData -> stringResource(R.string.delete_and_sync_data_message)
                    ConfirmDialog.ClearClipboard -> stringResource(R.string.clear_clp_db_confirm)
                    null -> null
                },
                onDismissRequest = { dialog = null },
            ) {
                DialogActionButtons(
                    onConfirm = {
                        val action = dialog
                        dialog = null
                        when (action) {
                            ConfirmDialog.Restart -> fragment.lifecycleScope.launch {
                                FcitxDaemon.restartFcitx()
                                context.toast(R.string.done)
                            }

                            ConfirmDialog.DeleteData -> fragment.lifecycleScope.launch {
                                withContext(Dispatchers.IO) {
                                    DataManager.deleteAndSync()
                                }
                                context.toast(R.string.synced)
                            }

                            ConfirmDialog.ClearClipboard -> fragment.lifecycleScope.launch {
                                withContext(Dispatchers.IO) {
                                    ClipboardManager.nukeTable()
                                }
                                context.toast(R.string.done)
                            }

                            null -> {}
                        }
                    },
                    onDismiss = { dialog = null },
                )
            }
        }
    }
}

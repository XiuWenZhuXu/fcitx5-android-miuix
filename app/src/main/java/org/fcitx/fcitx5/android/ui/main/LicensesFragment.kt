/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2023 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.ui.main

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.License
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.ui.main.settings.miuix.MiuixSettingsPage
import org.fcitx.fcitx5.android.ui.main.settings.miuix.SettingsGroup
import org.fcitx.fcitx5.android.ui.main.settings.miuix.SettingsLazyColumn
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference

class LicensesFragment : Fragment() {

    private data class LicenseItem(
        val uniqueId: String,
        val version: String,
        val licenses: List<License>,
        val summary: String,
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val fragment = this
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { LicensesScreen(fragment) }
        }
    }

    @Composable
    private fun LicensesScreen(fragment: LicensesFragment) {
        val context = LocalContext.current
        var items by remember { mutableStateOf<List<LicenseItem>?>(null) }
        LaunchedEffect(Unit) {
            items = withContext(Dispatchers.IO) {
                val jsonString = context.resources.openRawResource(R.raw.aboutlibraries)
                    .bufferedReader()
                    .use { it.readText() }
                Libs.Builder()
                    .withJson(jsonString)
                    .build()
                    .libraries
                    .sortedBy {
                        if (it.tag == "native") it.uniqueId.uppercase() else it.uniqueId.lowercase()
                    }
                    .map { lib ->
                        LicenseItem(
                            uniqueId = lib.uniqueId,
                            version = lib.artifactVersion.orEmpty(),
                            licenses = lib.licenses.toList(),
                            summary = lib.licenses.joinToString { l -> l.spdxId ?: l.name },
                        )
                    }
            }
        }
        val grouped = remember(items) {
            items?.groupBy { it.uniqueId.firstOrNull()?.uppercaseChar() ?: '#' }
        }
        var picker by remember { mutableStateOf<Pair<String, List<License>>?>(null) }
        val openLicense: (License) -> Unit = { license ->
            val url = license.url
            if (!url.isNullOrBlank()) {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (_: Exception) {
                }
            }
        }
        MiuixSettingsPage(
            title = stringResource(R.string.license),
            onBack = { fragment.findNavController().popBackStack() },
        ) { padding ->
            SettingsLazyColumn(padding) {
                if (grouped != null) {
                    grouped.forEach { (letter, entries) ->
                        item(key = "group_$letter") {
                            SettingsGroup(title = letter.toString()) {
                                entries.forEach { entry ->
                                    key(entry.uniqueId) {
                                        ArrowPreference(
                                            title = "${entry.uniqueId}:${entry.version}",
                                            summary = entry.summary,
                                            onClick = {
                                                when (entry.licenses.size) {
                                                    0 -> {}
                                                    1 -> openLicense(entry.licenses.first())
                                                    else -> picker =
                                                        entry.uniqueId to entry.licenses
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            OverlayDialog(
                show = picker != null,
                title = picker?.first,
                onDismissRequest = { picker = null },
            ) {
                val current = picker
                if (current != null) {
                    Column {
                        current.second.forEach { license ->
                            ArrowPreference(
                                title = license.spdxId ?: license.name,
                                onClick = {
                                    picker = null
                                    openLicense(license)
                                },
                            )
                        }
                        TextButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = { picker = null },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2025 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.ui.main

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import org.fcitx.fcitx5.android.BuildConfig
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.ui.main.settings.SettingsRoute
import org.fcitx.fcitx5.android.ui.main.settings.miuix.MiuixSettingsPage
import org.fcitx.fcitx5.android.ui.main.settings.miuix.SettingsGroup
import org.fcitx.fcitx5.android.ui.main.settings.miuix.SettingsLazyColumn
import org.fcitx.fcitx5.android.utils.Const
import org.fcitx.fcitx5.android.utils.formatDateTime
import org.fcitx.fcitx5.android.utils.navigateWithAnim
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.preference.ArrowPreference

class AboutFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val fragment = this
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { AboutScreen(fragment) }
        }
    }

    @Composable
    private fun AboutScreen(fragment: AboutFragment) {
        val context = LocalContext.current
        MiuixSettingsPage(
            title = stringResource(R.string.about),
            onBack = { fragment.findNavController().popBackStack() },
        ) { padding ->
            SettingsLazyColumn(padding) {
                item(key = "links") {
                    SettingsGroup {
                        ArrowPreference(
                            title = stringResource(R.string.privacy_policy),
                            onClick = { context.openUrl(Const.privacyPolicyUrl) },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.open_source_licenses),
                            summary = stringResource(R.string.licenses_of_third_party_libraries),
                            onClick = { fragment.navigateWithAnim(SettingsRoute.License) },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.source_code),
                            summary = stringResource(R.string.github_repo),
                            onClick = { context.openUrl(Const.githubRepo) },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.license),
                            summary = Const.licenseSpdxId,
                            onClick = { context.openUrl(Const.licenseUrl) },
                        )
                    }
                }
                item(key = "version") {
                    SettingsGroup(title = stringResource(R.string.version)) {
                        BasicComponent(
                            title = stringResource(R.string.current_version),
                            summary = Const.versionName,
                        )
                        ArrowPreference(
                            title = stringResource(R.string.build_git_hash),
                            summary = BuildConfig.BUILD_GIT_HASH,
                            onClick = {
                                val commit = BuildConfig.BUILD_GIT_HASH.substringBefore('-')
                                context.openUrl("${Const.githubRepo}/commit/$commit")
                            },
                        )
                        BasicComponent(
                            title = stringResource(R.string.build_time),
                            summary = formatDateTime(BuildConfig.BUILD_TIME),
                        )
                    }
                }
            }
        }
    }

    private fun Context.openUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

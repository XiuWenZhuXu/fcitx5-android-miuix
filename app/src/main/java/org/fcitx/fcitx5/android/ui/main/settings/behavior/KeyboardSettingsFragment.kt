/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2023 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.ui.main.settings.behavior

import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.data.prefs.AppPrefs
import org.fcitx.fcitx5.android.ui.main.settings.miuix.MiuixManagedPreferenceFragment

class KeyboardSettingsFragment : MiuixManagedPreferenceFragment(
    AppPrefs.getInstance().keyboard,
    R.string.virtual_keyboard,
)

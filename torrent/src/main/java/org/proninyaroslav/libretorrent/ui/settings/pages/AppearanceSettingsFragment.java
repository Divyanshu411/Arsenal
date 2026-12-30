/*
 * Copyright (C) 2016-2025 Yaroslav Pronin <proninyaroslav@mail.ru>
 *
 * This file is part of LibreTorrent.
 *
 * LibreTorrent is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * LibreTorrent is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with LibreTorrent.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.proninyaroslav.libretorrent.ui.settings.pages;

import android.content.Context;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;


import org.proninyaroslav.libretorrent.R;
import org.proninyaroslav.libretorrent.core.RepositoryHelper;
import org.proninyaroslav.libretorrent.core.model.data.preferences.PrefTheme;
import org.proninyaroslav.libretorrent.core.settings.SettingsRepository;
import org.proninyaroslav.libretorrent.ui.settings.CustomPreferenceFragment;

public class AppearanceSettingsFragment extends CustomPreferenceFragment
        implements Preference.OnPreferenceChangeListener {
    private AppCompatActivity activity;
    private SettingsRepository pref;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);

        if (context instanceof AppCompatActivity a) {
            activity = a;
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.appBar.setTitle(R.string.pref_header_appearance);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (activity == null) {
            activity = (AppCompatActivity) requireActivity();
        }

        pref = RepositoryHelper.getSettingsRepository(activity.getApplicationContext());

        String keyTheme = getString(R.string.pref_key_theme);
        ListPreference theme = findPreference(keyTheme);
        if (theme != null) {
            var themeVal = pref.theme();
            theme.setValueIndex(themeVal.getId());
            bindOnPreferenceChangeListener(theme);
        }

        String keyBlackBackground = getString(R.string.pref_key_theme_black_backgrounds);
        SwitchPreferenceCompat blackBackground = findPreference(keyBlackBackground);
        if (blackBackground != null) {
            blackBackground.setChecked(pref.blackBackgrounds());
            bindOnPreferenceChangeListener(blackBackground);
        }

        String keyDynamicColors = getString(R.string.pref_key_theme_dynamic_colors);
        SwitchPreferenceCompat dynamicColors = findPreference(keyDynamicColors);
        if (dynamicColors != null) {
            dynamicColors.setChecked(pref.dynamicColors());
            bindOnPreferenceChangeListener(dynamicColors);
        }

        String keyTorrentFinishNotify = getString(R.string.pref_key_torrent_finish_notify);
        SwitchPreferenceCompat torrentFinishNotify = findPreference(keyTorrentFinishNotify);
        if (torrentFinishNotify != null) {
            torrentFinishNotify.setChecked(pref.torrentFinishNotify());
            bindOnPreferenceChangeListener(torrentFinishNotify);
        }

        String keyForegroundNotifyStatusFilter = getString(R.string.pref_key_foreground_notify_status_filter);
        ListPreference foregroundNotifyStatusFilter = findPreference(keyForegroundNotifyStatusFilter);
        if (foregroundNotifyStatusFilter != null) {
            int type = Integer.parseInt(pref.foregroundNotifyStatusFilter());
            foregroundNotifyStatusFilter.setValueIndex(type);
            bindOnPreferenceChangeListener(foregroundNotifyStatusFilter);
        }

        String keyForegroundNotifySorting = getString(R.string.pref_key_foreground_notify_sorting);
        ListPreference foregroundNotifySorting = findPreference(keyForegroundNotifySorting);
        if (foregroundNotifySorting != null) {
            int type = Integer.parseInt(pref.foregroundNotifySorting());
            foregroundNotifySorting.setValueIndex(type);
            bindOnPreferenceChangeListener(foregroundNotifySorting);
        }

        String keyCombinedPauseButton = getString(R.string.pref_key_foreground_notify_combined_pause_button);
        SwitchPreferenceCompat combinedPauseButton = findPreference(keyCombinedPauseButton);
        if (combinedPauseButton != null) {
            combinedPauseButton.setChecked(pref.foregroundNotifyCombinedPauseButton());
            bindOnPreferenceChangeListener(combinedPauseButton);
        }
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.pref_appearance, rootKey);
    }

    private void bindOnPreferenceChangeListener(Preference preference) {
        preference.setOnPreferenceChangeListener(this);
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (preference.getKey().equals(getString(R.string.pref_key_theme))) {
            int id = Integer.parseInt((String) newValue);
            pref.theme(PrefTheme.fromId(id));
        } else if (preference.getKey().equals(getString(R.string.pref_key_theme_dynamic_colors))) {
            pref.dynamicColors((boolean) newValue);

        } else if (preference.getKey().equals(getString(R.string.pref_key_theme_black_backgrounds))) {
            pref.blackBackgrounds((boolean) newValue);

        } else  if (preference.getKey().equals(getString(R.string.pref_key_torrent_finish_notify))) {
            pref.torrentFinishNotify((boolean) newValue);

        } else if (preference.getKey().equals(getString(R.string.pref_key_foreground_notify_status_filter))) {
            pref.foregroundNotifyStatusFilter((String) newValue);

        } else if (preference.getKey().equals(getString(R.string.pref_key_foreground_notify_sorting))) {
            pref.foregroundNotifySorting((String) newValue);

        } else if (preference.getKey().equals(getString(R.string.pref_key_foreground_notify_combined_pause_button))) {
            pref.foregroundNotifyCombinedPauseButton((boolean) newValue);
        }

        return true;
    }
}

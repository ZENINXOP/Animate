package com.animate.ui;

import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceManager;

import com.rarepebble.colorpicker.ColorPreference;
import java.util.Objects;
import com.animate.R;

public class PreferencesFragment extends PreferenceFragmentCompat implements SharedPreferences.OnSharedPreferenceChangeListener {
    private boolean paused = true;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.preferences, rootKey);
        Objects.requireNonNull(getPreferenceScreen().getSharedPreferences()).registerOnSharedPreferenceChangeListener(this);
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        // TODO: First line: When model sheets are hidden, getContext() just becomes null and the sheets aren't destroyed
        if (getContext() == null) return;
        if (paused) {
            // Either updates the fragment if preferences have been externally updated
            setPreferencesFromResource(R.xml.preferences, getPreferenceScreen().getKey());
        } else if (getActivity() instanceof MainActivity) {
            // or in some cases like document size, runs code after some settings are set
            MainActivity activity = (MainActivity) getActivity();
            activity.setCanvasSize(
                    Float.parseFloat(sharedPreferences.getString("documentWidth", "816")),
                    Float.parseFloat(sharedPreferences.getString("documentHeight", "1056"))
            );
            activity.updateBottomBarColors(
                    sharedPreferences.getInt("fillColor", 0x10000000),
                    sharedPreferences.getInt("strokeColor", 0x10000000)
            );
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        paused = false;
    }

    @Override
    public void onPause() {
        super.onPause();
        paused = true;
    }

    @Override
    public void onDisplayPreferenceDialog(@NonNull androidx.preference.Preference preference) {
        if (preference instanceof ColorPreference) {
            ((ColorPreference) preference).showDialog(this, 0);
        } else super.onDisplayPreferenceDialog(preference);
    }
}

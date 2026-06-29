package com.animate.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.animate.R;

public class SettingsBottomSheet extends BottomSheetDialogFragment {

    public static final String TAG = "SettingsBottomSheet";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        // Inflates settings XML
        getChildFragmentManager()
                .beginTransaction()
                .replace(R.id.moreOptionsPreferences, new PreferencesFragment())
                .commit();
        return inflater.inflate(R.layout.settings_popup, container, false);
    }
}

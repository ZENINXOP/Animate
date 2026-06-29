package com.animate.ui;

import android.annotation.SuppressLint;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.DialogFragment;
import androidx.preference.PreferenceManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

import com.animate.R;

public class ColorPickerDialog extends DialogFragment {

    private String prefName;
    private int currentColor;
    private boolean isUpdating = false;

    private HsvColorWheelView colorWheel;
    private SeekBar sbBrightness;
    private View viewColorPreview;
    private EditText etHexCode;
    private ImageButton btnEyedropper;
    
    private SeekBar sbRed, sbGreen, sbBlue;
    private TextView tvRedValue, tvGreenValue, tvBlueValue;
    private ViewGroup layoutRecentColors;

    public ColorPickerDialog(String prefName) {
        this.prefName = prefName;
    }

    public ColorPickerDialog() {
        this.prefName = "strokeColor";
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext());
        
        LayoutInflater inflater = requireActivity().getLayoutInflater();
        View view = inflater.inflate(R.layout.dialog_color_picker, null);
        
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(requireContext());
        String prefix = (getActivity() instanceof MainActivity && ((MainActivity) getActivity()).getProjectId() != null)
                ? ((MainActivity) getActivity()).getProjectId() : "global";
        currentColor = preferences.getInt(prefix + "_" + prefName, preferences.getInt(prefName, Color.BLACK));

        colorWheel = view.findViewById(R.id.colorWheel);
        sbBrightness = view.findViewById(R.id.sbBrightness);
        viewColorPreview = view.findViewById(R.id.viewColorPreviewNew);
        etHexCode = view.findViewById(R.id.etHexCode);
        btnEyedropper = view.findViewById(R.id.btnEyedropper);

        sbRed = view.findViewById(R.id.sbRed);
        sbGreen = view.findViewById(R.id.sbGreen);
        sbBlue = view.findViewById(R.id.sbBlue);
        tvRedValue = view.findViewById(R.id.tvRedValue);
        tvGreenValue = view.findViewById(R.id.tvGreenValue);
        tvBlueValue = view.findViewById(R.id.tvBlueValue);
        layoutRecentColors = view.findViewById(R.id.gridSwatches);

        // Eyedropper action
        btnEyedropper.setOnClickListener(v -> {
            dismiss();
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).startEyedropperMode();
            }
        });

        // Initialize UI values
        updateColorViews(currentColor);

        // Wheel listeners
        colorWheel.setOnColorChangeListener(color -> {
            if (!isUpdating) {
                int blendedColor = blendValue(color, sbBrightness.getProgress() / 100.0f);
                updateColorViews(blendedColor);
            }
        });

        sbBrightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isUpdating) {
                    colorWheel.setBrightness(progress / 100.0f);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // RGB SeekBar listeners
        SeekBar.OnSeekBarChangeListener rgbListener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !isUpdating) {
                    int r = sbRed.getProgress();
                    int g = sbGreen.getProgress();
                    int b = sbBlue.getProgress();
                    updateColorViews(Color.rgb(r, g, b));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        };
        sbRed.setOnSeekBarChangeListener(rgbListener);
        sbGreen.setOnSeekBarChangeListener(rgbListener);
        sbBlue.setOnSeekBarChangeListener(rgbListener);

        // Hex text listener
        etHexCode.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (!isUpdating) {
                    String hex = s.toString().trim();
                    if (hex.length() == 7 && hex.startsWith("#")) {
                        try {
                            int parsed = Color.parseColor(hex);
                            updateColorViews(parsed);
                        } catch (IllegalArgumentException ignored) {}
                    }
                }
            }
        });

        // Populate recent colors
        populateRecentColors();

        builder.setTitle("Pick Color")
                .setView(view)
                .setPositiveButton("Ok", (dialog, which) -> {
                    String dialogPrefix = (getActivity() instanceof MainActivity && ((MainActivity) getActivity()).getProjectId() != null)
                            ? ((MainActivity) getActivity()).getProjectId() : "global";
                    preferences.edit()
                            .putInt(dialogPrefix + "_" + prefName, currentColor)
                            .putInt(prefName, currentColor)
                            .apply();
                    addRecentColor(requireContext(), currentColor);

                    if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).updateBottomBarColors(
                                preferences.getInt("fillColor", 0x10000000),
                                preferences.getInt("strokeColor", 0x10000000)
                        );
                    }
                })
                .setNegativeButton("Cancel", null);

        return builder.create();
    }

    @SuppressLint("SetTextI18n")
    private void updateColorViews(int color) {
        isUpdating = true;
        currentColor = color;

        // Update wheel
        colorWheel.setColor(color);
        sbBrightness.setProgress((int) (colorWheel.getBrightness() * 100));

        // Update preview
        viewColorPreview.setBackgroundColor(color);

        // Update HEX
        String hex = String.format("#%06X", (0xFFFFFF & color));
        etHexCode.setText(hex);
        etHexCode.setSelection(hex.length());

        // Update RGB SeekBars
        int r = Color.red(color);
        int g = Color.green(color);
        int b = Color.blue(color);
        sbRed.setProgress(r);
        sbGreen.setProgress(g);
        sbBlue.setProgress(b);
        tvRedValue.setText(String.valueOf(r));
        tvGreenValue.setText(String.valueOf(g));
        tvBlueValue.setText(String.valueOf(b));

        isUpdating = false;
    }

    private int blendValue(int color, float value) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[2] = value;
        return Color.HSVToColor(hsv);
    }

    private void populateRecentColors() {
        layoutRecentColors.removeAllViews();
        List<Integer> recents = getRecentColors(requireContext());
        for (int c : recents) {
            View circle = new View(requireContext());
            int size = (int) (36 * getResources().getDisplayMetrics().density);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMargins(6, 6, 6, 6);
            circle.setLayoutParams(params);
            
            android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
            gd.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            gd.setColor(c);
            gd.setStroke(2, Color.LTGRAY);
            circle.setBackground(gd);
            
            circle.setOnClickListener(v -> updateColorViews(c));
            layoutRecentColors.addView(circle);
        }
    }

    public static List<Integer> getRecentColors(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        String saved = prefs.getString("recent_colors_csv", "");
        List<Integer> list = new ArrayList<>();
        if (!saved.isEmpty()) {
            for (String s : saved.split(",")) {
                try {
                    list.add(Integer.parseInt(s));
                } catch (NumberFormatException ignored) {}
            }
        }
        if (list.isEmpty()) {
            int[] defaults = {0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFF000000, 0xFFFFFFFF};
            for (int c : defaults) list.add(c);
        }
        return list;
    }

    public static void addRecentColor(Context context, int color) {
        List<Integer> list = getRecentColors(context);
        list.remove(Integer.valueOf(color));
        list.add(0, color);
        if (list.size() > 8) {
            list.remove(list.size() - 1);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            sb.append(list.get(i));
            if (i < list.size() - 1) sb.append(",");
        }
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putString("recent_colors_csv", sb.toString()).apply();
    }
}

package com.animate.ui;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;

import com.animate.R;
import com.animate.engine.BrushManager;
import com.animate.model.BrushCategory;
import com.animate.model.BrushInfo;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class BrushCustomizerBottomSheet extends BottomSheetDialogFragment {
    public static final String TAG = "BrushCustomizerBottomSheet";

    private BrushInfo brush;
    private boolean isNew;
    private OnBrushSavedListener savedListener;

    private EditText etCustomBrushName;
    private Spinner spCustomBrushCategory;
    private Spinner spCustomBrushStamp;
    private Spinner spCustomBrushTexture;
    private SwitchCompat swCustomFollowRotation;

    private SeekBar sbCustomSize, sbCustomOpacity, sbCustomFlow, sbCustomHardness,
            sbCustomSpacing, sbCustomScatter, sbCustomAngle, sbCustomRandomSize,
            sbCustomRandomOpacity, sbCustomWetness, sbCustomTextureOpacity;

    private TextView tvCustomSizeVal, tvCustomOpacityVal, tvCustomFlowVal, tvCustomHardnessVal,
            tvCustomSpacingVal, tvCustomScatterVal, tvCustomAngleVal, tvCustomRandomSizeVal,
            tvCustomRandomOpacityVal, tvCustomWetnessVal, tvCustomTextureOpacityVal;

    public interface OnBrushSavedListener {
        void onBrushSaved(BrushInfo brush);
    }

    public static BrushCustomizerBottomSheet newInstance(BrushInfo brush, boolean isNew, OnBrushSavedListener listener) {
        BrushCustomizerBottomSheet fragment = new BrushCustomizerBottomSheet();
        fragment.brush = brush;
        fragment.isNew = isNew;
        fragment.savedListener = listener;
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_brush_customizer, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TextView tvTitle = view.findViewById(R.id.tvCustomizerTitle);
        tvTitle.setText(isNew ? "Create New Brush" : "Customize: " + brush.humanizeName());

        etCustomBrushName = view.findViewById(R.id.etCustomBrushName);
        spCustomBrushCategory = view.findViewById(R.id.spCustomBrushCategory);
        spCustomBrushStamp = view.findViewById(R.id.spCustomBrushStamp);
        spCustomBrushTexture = view.findViewById(R.id.spCustomBrushTexture);
        swCustomFollowRotation = view.findViewById(R.id.swCustomFollowRotation);

        sbCustomSize = view.findViewById(R.id.sbCustomSize);
        sbCustomOpacity = view.findViewById(R.id.sbCustomOpacity);
        sbCustomFlow = view.findViewById(R.id.sbCustomFlow);
        sbCustomHardness = view.findViewById(R.id.sbCustomHardness);
        sbCustomSpacing = view.findViewById(R.id.sbCustomSpacing);
        sbCustomScatter = view.findViewById(R.id.sbCustomScatter);
        sbCustomAngle = view.findViewById(R.id.sbCustomAngle);
        sbCustomRandomSize = view.findViewById(R.id.sbCustomRandomSize);
        sbCustomRandomOpacity = view.findViewById(R.id.sbCustomRandomOpacity);
        sbCustomWetness = view.findViewById(R.id.sbCustomWetness);
        sbCustomTextureOpacity = view.findViewById(R.id.sbCustomTextureOpacity);

        tvCustomSizeVal = view.findViewById(R.id.tvCustomSizeVal);
        tvCustomOpacityVal = view.findViewById(R.id.tvCustomOpacityVal);
        tvCustomFlowVal = view.findViewById(R.id.tvCustomFlowVal);
        tvCustomHardnessVal = view.findViewById(R.id.tvCustomHardnessVal);
        tvCustomSpacingVal = view.findViewById(R.id.tvCustomSpacingVal);
        tvCustomScatterVal = view.findViewById(R.id.tvCustomScatterVal);
        tvCustomAngleVal = view.findViewById(R.id.tvCustomAngleVal);
        tvCustomRandomSizeVal = view.findViewById(R.id.tvCustomRandomSizeVal);
        tvCustomRandomOpacityVal = view.findViewById(R.id.tvCustomRandomOpacityVal);
        tvCustomWetnessVal = view.findViewById(R.id.tvCustomWetnessVal);
        tvCustomTextureOpacityVal = view.findViewById(R.id.tvCustomTextureOpacityVal);

        Button btnSave = view.findViewById(R.id.btnSaveBrush);
        btnSave.setOnClickListener(v -> saveAndDismiss());

        initializeFields();
    }

    private void initializeFields() {
        etCustomBrushName.setText(brush.getName());

        // Category Spinner Setup
        List<String> categories = new ArrayList<>();
        for (BrushCategory cat : BrushCategory.values()) {
            if (cat != BrushCategory.ALL && cat != BrushCategory.FAVORITES) {
                categories.add(cat.getDisplayName());
            }
        }
        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, categories);
        catAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spCustomBrushCategory.setAdapter(catAdapter);
        
        int catIndex = categories.indexOf(brush.getCategory().getDisplayName());
        if (catIndex >= 0) spCustomBrushCategory.setSelection(catIndex);

        // Stamp Spinner Setup
        String[] stamps = {"none", "chain_link", "stitch_cross", "stitch_line", "star_4pt", "star_6pt",
                "star_8pt", "dot_solid", "dot_hollow", "cross_ortho", "cross_diag", "hatching_parallel",
                "hatching_cross", "hatching_circular", "stripes_horiz", "grid_square", "houndstooth",
                "speed_lines", "flash_bolt", "wedge_shape", "lace_scallop", "ripple_wave", "tube_shape",
                "pile_lines"};
        ArrayAdapter<String> stampAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, stamps);
        stampAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spCustomBrushStamp.setAdapter(stampAdapter);

        String currentStamp = brush.getStamp();
        if (currentStamp == null || currentStamp.isEmpty()) currentStamp = "none";
        int stampIndex = 0;
        for (int i = 0; i < stamps.length; i++) {
            if (stamps[i].equals(currentStamp)) {
                stampIndex = i;
                break;
            }
        }
        spCustomBrushStamp.setSelection(stampIndex);
        swCustomFollowRotation.setChecked(brush.isFollowRotation());

        // Texture Spinner Setup
        String[] textures = {"none", "paper_tooth.png", "canvas_weave.png"};
        ArrayAdapter<String> texAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, textures);
        texAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spCustomBrushTexture.setAdapter(texAdapter);

        String currentTex = brush.getTexture();
        if (currentTex == null || currentTex.isEmpty()) currentTex = "none";
        int texIndex = 0;
        for (int i = 0; i < textures.length; i++) {
            if (textures[i].equals(currentTex)) {
                texIndex = i;
                break;
            }
        }
        spCustomBrushTexture.setSelection(texIndex);

        // Slider Setups
        setupSliders();
    }

    private void setupSliders() {
        // Size (1 to 200px)
        sbCustomSize.setProgress((int) (brush.getSize() - 1.0f));
        tvCustomSizeVal.setText(String.format(Locale.US, "%.1fpx", brush.getSize()));
        sbCustomSize.setOnSeekBarChangeListener(new SimpleOnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvCustomSizeVal.setText(String.format(Locale.US, "%.1fpx", progress + 1.0f));
            }
        });

        // Opacity (0 to 100)
        sbCustomOpacity.setProgress((int) (brush.getOpacity() * 100));
        tvCustomOpacityVal.setText(String.format(Locale.US, "%d%%", (int) (brush.getOpacity() * 100)));
        sbCustomOpacity.setOnSeekBarChangeListener(new SimpleOnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvCustomOpacityVal.setText(String.format(Locale.US, "%d%%", progress));
            }
        });

        // Flow (0 to 100)
        sbCustomFlow.setProgress((int) (brush.getFlow() * 100));
        tvCustomFlowVal.setText(String.format(Locale.US, "%d%%", (int) (brush.getFlow() * 100)));
        sbCustomFlow.setOnSeekBarChangeListener(new SimpleOnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvCustomFlowVal.setText(String.format(Locale.US, "%d%%", progress));
            }
        });

        // Hardness (0 to 100)
        sbCustomHardness.setProgress((int) (brush.getHardness() * 100));
        tvCustomHardnessVal.setText(String.format(Locale.US, "%d%%", (int) (brush.getHardness() * 100)));
        sbCustomHardness.setOnSeekBarChangeListener(new SimpleOnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvCustomHardnessVal.setText(String.format(Locale.US, "%d%%", progress));
            }
        });

        // Spacing (1 to 200%)
        sbCustomSpacing.setProgress((int) (brush.getSpacing() * 100 - 1));
        tvCustomSpacingVal.setText(String.format(Locale.US, "%d%%", (int) (brush.getSpacing() * 100)));
        sbCustomSpacing.setOnSeekBarChangeListener(new SimpleOnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvCustomSpacingVal.setText(String.format(Locale.US, "%d%%", progress + 1));
            }
        });

        // Scatter (0 to 200%)
        sbCustomScatter.setProgress((int) (brush.getScatter() * 100));
        tvCustomScatterVal.setText(String.format(Locale.US, "%d%%", (int) (brush.getScatter() * 100)));
        sbCustomScatter.setOnSeekBarChangeListener(new SimpleOnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvCustomScatterVal.setText(String.format(Locale.US, "%d%%", progress));
            }
        });

        // Angle (0 to 360)
        sbCustomAngle.setProgress((int) (brush.getAngle()));
        tvCustomAngleVal.setText(String.format(Locale.US, "%d°", (int) (brush.getAngle())));
        sbCustomAngle.setOnSeekBarChangeListener(new SimpleOnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvCustomAngleVal.setText(String.format(Locale.US, "%d°", progress));
            }
        });

        // Random Size (0 to 100)
        sbCustomRandomSize.setProgress((int) (brush.getRandomSize() * 100));
        tvCustomRandomSizeVal.setText(String.format(Locale.US, "%d%%", (int) (brush.getRandomSize() * 100)));
        sbCustomRandomSize.setOnSeekBarChangeListener(new SimpleOnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvCustomRandomSizeVal.setText(String.format(Locale.US, "%d%%", progress));
            }
        });

        // Random Opacity (0 to 100)
        sbCustomRandomOpacity.setProgress((int) (brush.getRandomOpacity() * 100));
        tvCustomRandomOpacityVal.setText(String.format(Locale.US, "%d%%", (int) (brush.getRandomOpacity() * 100)));
        sbCustomRandomOpacity.setOnSeekBarChangeListener(new SimpleOnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvCustomRandomOpacityVal.setText(String.format(Locale.US, "%d%%", progress));
            }
        });

        // Wetness (0 to 100)
        sbCustomWetness.setProgress((int) (brush.getWetness() * 100));
        tvCustomWetnessVal.setText(String.format(Locale.US, "%d%%", (int) (brush.getWetness() * 100)));
        sbCustomWetness.setOnSeekBarChangeListener(new SimpleOnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvCustomWetnessVal.setText(String.format(Locale.US, "%d%%", progress));
            }
        });

        // Texture Opacity (0 to 100)
        sbCustomTextureOpacity.setProgress((int) (brush.getTextureOpacity() * 100));
        tvCustomTextureOpacityVal.setText(String.format(Locale.US, "%d%%", (int) (brush.getTextureOpacity() * 100)));
        sbCustomTextureOpacity.setOnSeekBarChangeListener(new SimpleOnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvCustomTextureOpacityVal.setText(String.format(Locale.US, "%d%%", progress));
            }
        });
    }

    private void saveAndDismiss() {
        String name = etCustomBrushName.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(getContext(), "Please enter a brush name", Toast.LENGTH_SHORT).show();
            return;
        }

        BrushCategory category = BrushCategory.PEN;
        String categoryName = spCustomBrushCategory.getSelectedItem().toString();
        for (BrushCategory cat : BrushCategory.values()) {
            if (cat.getDisplayName().equals(categoryName)) {
                category = cat;
                break;
            }
        }

        BrushInfo finalBrush;
        if (isNew) {
            String cleanId = "dl_custom_" + System.currentTimeMillis();
            finalBrush = new BrushInfo(cleanId, name, category);
        } else {
            finalBrush = brush;
            finalBrush.setName(name);
            finalBrush.setCategory(category);
        }

        // Set properties from controls
        finalBrush.setSize(sbCustomSize.getProgress() + 1.0f);
        finalBrush.setOpacity(sbCustomOpacity.getProgress() / 100.0f);
        finalBrush.setFlow(sbCustomFlow.getProgress() / 100.0f);
        finalBrush.setHardness(sbCustomHardness.getProgress() / 100.0f);
        finalBrush.setSpacing((sbCustomSpacing.getProgress() + 1.0f) / 100.0f);
        finalBrush.setScatter(sbCustomScatter.getProgress() / 100.0f);
        finalBrush.setAngle(sbCustomAngle.getProgress());
        finalBrush.setRandomSize(sbCustomRandomSize.getProgress() / 100.0f);
        finalBrush.setRandomOpacity(sbCustomRandomOpacity.getProgress() / 100.0f);
        finalBrush.setWetness(sbCustomWetness.getProgress() / 100.0f);
        finalBrush.setTextureOpacity(sbCustomTextureOpacity.getProgress() / 100.0f);

        // Get Stamp
        String stamp = spCustomBrushStamp.getSelectedItem().toString();
        if (stamp.equals("none")) stamp = null;
        finalBrush.setStamp(stamp);
        finalBrush.setFollowRotation(swCustomFollowRotation.isChecked());

        // Get Texture
        String texture = spCustomBrushTexture.getSelectedItem().toString();
        if (texture.equals("none")) texture = null;
        finalBrush.setTexture(texture);

        // Save via BrushManager
        boolean success = BrushManager.getInstance(requireContext()).saveCustomBrush(finalBrush);
        if (success) {
            if (savedListener != null) {
                savedListener.onBrushSaved(finalBrush);
            }
            Toast.makeText(getContext(), "Brush saved successfully", Toast.LENGTH_SHORT).show();
            dismiss();
        } else {
            Toast.makeText(getContext(), "Error saving brush", Toast.LENGTH_SHORT).show();
        }
    }

    private static abstract class SimpleOnSeekBarChangeListener implements SeekBar.OnSeekBarChangeListener {
        @Override public void onStartTrackingTouch(SeekBar seekBar) {}
        @Override public void onStopTrackingTouch(SeekBar seekBar) {}
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog != null) {
            View bottomSheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                // Keep strictly half screen (520dp) just like browser
                ViewGroup.LayoutParams layoutParams = bottomSheet.getLayoutParams();
                if (layoutParams != null) {
                    int peekHeightPx = (int) (520 * getResources().getDisplayMetrics().density);
                    layoutParams.height = peekHeightPx;
                    bottomSheet.setLayoutParams(layoutParams);
                }

                BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(bottomSheet);
                int peekHeightPx = (int) (520 * getResources().getDisplayMetrics().density);
                behavior.setPeekHeight(peekHeightPx);
                behavior.setFitToContents(true);
                behavior.setSkipCollapsed(true);
                behavior.setHideable(true);
                behavior.setDraggable(false);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            }
        }
    }
}

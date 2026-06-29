package com.animate.ui;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import com.animate.R;
import com.animate.model.Brush;

public class BrushSettingsBottomSheet extends BottomSheetDialogFragment {
    public static final String TAG = "BrushSettingsBottomSheet";
    private static final String ARG_IS_ERASER = "is_eraser";

    private boolean isEraser;
    private Brush activeBrush;
    
    private SeekBar sbSize, sbOpacity, sbFlow, sbHardness, sbSpacing;
    private TextView tvSizeVal, tvOpacityVal, tvFlowVal, tvHardnessVal, tvSpacingVal;

    public static BrushSettingsBottomSheet newInstance(boolean isEraser) {
        BrushSettingsBottomSheet fragment = new BrushSettingsBottomSheet();
        Bundle args = new Bundle();
        args.putBoolean(ARG_IS_ERASER, isEraser);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            isEraser = getArguments().getBoolean(ARG_IS_ERASER);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.bottom_sheet_brush_settings, container, false);

        if (getActivity() instanceof MainActivity) {
            MainActivity activity = (MainActivity) getActivity();
            if (isEraser) {
                activeBrush = activity.getCanvas().eraserTool.getActiveBrush();
            } else {
                activeBrush = activity.getCanvas().paintTool.getActiveBrush();
            }
        }

        if (activeBrush == null) {
            dismiss();
            return view;
        }

        TextView tvTitle = view.findViewById(R.id.tvBrushSettingsTitle);
        tvTitle.setText(isEraser ? "Eraser Settings" : "Brush Settings");

        sbSize = view.findViewById(R.id.sbBrushSize);
        sbOpacity = view.findViewById(R.id.sbBrushOpacity);
        sbFlow = view.findViewById(R.id.sbBrushFlow);
        sbHardness = view.findViewById(R.id.sbBrushHardness);
        sbSpacing = view.findViewById(R.id.sbBrushSpacing);

        tvSizeVal = view.findViewById(R.id.tvBrushSizeValue);
        tvOpacityVal = view.findViewById(R.id.tvBrushOpacityValue);
        tvFlowVal = view.findViewById(R.id.tvBrushFlowValue);
        tvHardnessVal = view.findViewById(R.id.tvBrushHardnessValue);
        tvSpacingVal = view.findViewById(R.id.tvBrushSpacingValue);

        LinearLayout layoutPresets = view.findViewById(R.id.layoutBrushPresets);
        LinearLayout containerPresets = view.findViewById(R.id.layoutPresetsContainer);

        if (isEraser) {
            layoutPresets.setVisibility(View.GONE);
        } else {
            layoutPresets.setVisibility(View.VISIBLE);
            populatePresets(containerPresets);
        }

        setupSliders();
        return view;
    }

    @SuppressLint("SetTextI18n")
    private void setupSliders() {
        // Size (1 to 200)
        sbSize.setMax(199);
        sbSize.setProgress((int) (activeBrush.getSize() - 1));
        tvSizeVal.setText((int) activeBrush.getSize() + "px");
        sbSize.setOnSeekBarChangeListener(new SimpleSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float val = progress + 1;
                activeBrush.setSize(val);
                tvSizeVal.setText((int) val + "px");
            }
        });

        // Opacity (0 to 100)
        sbOpacity.setProgress((int) (activeBrush.getOpacity() * 100));
        tvOpacityVal.setText((int) (activeBrush.getOpacity() * 100) + "%");
        sbOpacity.setOnSeekBarChangeListener(new SimpleSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float val = progress / 100.0f;
                activeBrush.setOpacity(val);
                tvOpacityVal.setText(progress + "%");
            }
        });

        // Flow (0 to 100)
        sbFlow.setProgress((int) (activeBrush.getFlow() * 100));
        tvFlowVal.setText((int) (activeBrush.getFlow() * 100) + "%");
        sbFlow.setOnSeekBarChangeListener(new SimpleSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float val = progress / 100.0f;
                activeBrush.setFlow(val);
                tvFlowVal.setText(progress + "%");
            }
        });

        // Hardness (0 to 100)
        sbHardness.setProgress((int) (activeBrush.getHardness() * 100));
        tvHardnessVal.setText((int) (activeBrush.getHardness() * 100) + "%");
        sbHardness.setOnSeekBarChangeListener(new SimpleSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float val = progress / 100.0f;
                activeBrush.setHardness(val);
                tvHardnessVal.setText(progress + "%");
            }
        });

        // Spacing (1 to 100)
        sbSpacing.setMax(99);
        sbSpacing.setProgress((int) (activeBrush.getSpacing() * 100 - 1));
        tvSpacingVal.setText((int) (activeBrush.getSpacing() * 100) + "%");
        sbSpacing.setOnSeekBarChangeListener(new SimpleSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float val = (progress + 1) / 100.0f;
                activeBrush.setSpacing(val);
                tvSpacingVal.setText((progress + 1) + "%");
            }
        });
    }

    private void populatePresets(LinearLayout container) {
        container.removeAllViews();
        Brush.Type[] types = {
                Brush.Type.PEN, Brush.Type.PENCIL, Brush.Type.AIRBRUSH,
                Brush.Type.MARKER, Brush.Type.CALLIGRAPHY, Brush.Type.PAINT_BRUSH
        };
        String[] names = {"Pen", "Pencil", "Airbrush", "Marker", "Calligraphy", "Paint"};

        for (int i = 0; i < types.length; i++) {
            Brush.Type type = types[i];
            TextView tv = new TextView(getContext());
            tv.setText(names[i]);
            tv.setPadding(32, 16, 32, 16);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tv.setGravity(android.view.Gravity.CENTER);
            
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.setMargins(12, 8, 12, 8);
            tv.setLayoutParams(params);

            boolean isActive = (activeBrush.getType() == type);
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.OVAL);
            gd.setCornerRadius(16 * getResources().getDisplayMetrics().density);
            if (isActive) {
                gd.setColor(0xFF6200EE);
                tv.setTextColor(Color.WHITE);
                tv.setTypeface(null, android.graphics.Typeface.BOLD);
            } else {
                gd.setColor(Color.TRANSPARENT);
                gd.setStroke(2, Color.LTGRAY);
                tv.setTextColor(Color.DKGRAY);
            }
            tv.setBackground(gd);

            tv.setOnClickListener(v -> {
                if (getActivity() instanceof MainActivity) {
                    float currentSize = activeBrush.getSize();
                    Brush newBrush = Brush.createPreset(type, currentSize);
                    ((MainActivity) getActivity()).getCanvas().paintTool.setActiveBrush(newBrush);
                    dismiss();
                    BrushSettingsBottomSheet.newInstance(isEraser).show(getParentFragmentManager(), TAG);
                }
            });
            container.addView(tv);
        }
    }

    private static abstract class SimpleSeekBarChangeListener implements SeekBar.OnSeekBarChangeListener {
        @Override public void onStartTrackingTouch(SeekBar seekBar) {}
        @Override public void onStopTrackingTouch(SeekBar seekBar) {}
    }
}

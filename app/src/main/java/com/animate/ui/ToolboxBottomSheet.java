package com.animate.ui;

import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import com.animate.R;
import com.animate.databinding.BottomSheetToolboxBinding;
import com.animate.engine.DrawCanvas;
import com.animate.engine.RulerManager;
import com.animate.engine.SymmetryManager;
import com.animate.engine.tools.GradientTool;
import com.animate.engine.tools.ShapeTool;
import com.animate.model.ToolType;

public class ToolboxBottomSheet extends BottomSheetDialogFragment {
    public static final String TAG = "ToolboxBottomSheet";
    private BottomSheetToolboxBinding binding;
    private MainActivity mainActivity;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = BottomSheetToolboxBinding.inflate(inflater, container, false);
        mainActivity = (MainActivity) requireActivity();
        setupListeners();
        return binding.getRoot();
    }

    private void setupListeners() {
        DrawCanvas canvas = mainActivity.getDrawCanvas();

        binding.toolBrush.setOnClickListener(v -> {
            mainActivity.setTool(com.animate.model.ToolType.PAINT);
            dismiss();
        });

        binding.toolEraser.setOnClickListener(v -> {
            mainActivity.setTool(com.animate.model.ToolType.ERASER);
            dismiss();
        });

        binding.toolSelect.setOnClickListener(v -> {
            canvas.setTool(ToolType.SELECT);
            dismiss();
            showSelectionDialog(canvas);
        });

        binding.toolTransform.setOnClickListener(v -> {
            canvas.setTool(ToolType.TRANSFORM);
            dismiss();
        });

        binding.toolShape.setOnClickListener(v -> {
            canvas.setTool(ToolType.SHAPE);
            dismiss();
            showShapeDialog(canvas);
        });

        binding.toolFill.setOnClickListener(v -> {
            canvas.setTool(ToolType.FILL);
            dismiss();
            showFillDialog(canvas);
        });

        binding.toolText.setOnClickListener(v -> {
            canvas.setTool(ToolType.TEXT);
            dismiss();
            showTextDialog(canvas);
        });

        binding.toolSymmetry.setOnClickListener(v -> {
            dismiss();
            showSymmetryDialog(canvas);
        });

        binding.toolRuler.setOnClickListener(v -> {
            dismiss();
            showRulerDialog(canvas);
        });

        binding.toolGrid.setOnClickListener(v -> {
            dismiss();
            showGridDialog(canvas);
        });

        binding.toolCanvasView.setOnClickListener(v -> {
            dismiss();
            showCanvasNavDialog(canvas);
        });
    }

    private void showSelectionDialog(DrawCanvas canvas) {
        String[] options = {
            "Select Rectangle", 
            "Select Ellipse", 
            "Freehand Selection", 
            "Polygon Selection", 
            "Magic Wand Selection", 
            "Color Selection", 
            "Deselect", 
            "Invert Selection", 
            "Feather Selection", 
            "Expand Selection", 
            "Shrink Selection", 
            "Select All"
        };
        AlertDialog dialog = new AlertDialog.Builder(canvas.getContext(), AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Selection Tools")
                .setItems(options, (d, which) -> {
                    switch (which) {
                        case 0:
                            canvas.selectionTool.setSelectionType(com.animate.engine.tools.SelectionTool.Type.RECTANGLE);
                            Toast.makeText(canvas.getContext(), "Drag to select rectangular region", Toast.LENGTH_SHORT).show();
                            break;
                        case 1:
                            canvas.selectionTool.setSelectionType(com.animate.engine.tools.SelectionTool.Type.ELLIPSE);
                            Toast.makeText(canvas.getContext(), "Drag to select elliptical region", Toast.LENGTH_SHORT).show();
                            break;
                        case 2:
                            canvas.selectionTool.setSelectionType(com.animate.engine.tools.SelectionTool.Type.FREEHAND);
                            Toast.makeText(canvas.getContext(), "Draw freehand path to select region", Toast.LENGTH_SHORT).show();
                            break;
                        case 3:
                            canvas.selectionTool.setSelectionType(com.animate.engine.tools.SelectionTool.Type.POLYGON);
                            Toast.makeText(canvas.getContext(), "Tap vertices to construct polygon selection", Toast.LENGTH_SHORT).show();
                            break;
                        case 4:
                            canvas.selectionTool.setSelectionType(com.animate.engine.tools.SelectionTool.Type.MAGIC_WAND);
                            Toast.makeText(canvas.getContext(), "Tap to select contiguous pixels matching color", Toast.LENGTH_SHORT).show();
                            break;
                        case 5:
                            canvas.selectionTool.setSelectionType(com.animate.engine.tools.SelectionTool.Type.COLOR);
                            Toast.makeText(canvas.getContext(), "Tap to select all matching pixels across active layer", Toast.LENGTH_SHORT).show();
                            break;
                        case 6:
                            canvas.selectionManager.deselect();
                            canvas.invalidate();
                            break;
                        case 7:
                            canvas.selectionManager.invert();
                            canvas.invalidate();
                            break;
                        case 8:
                            canvas.selectionManager.feather(10);
                            canvas.invalidate();
                            break;
                        case 9:
                            canvas.selectionManager.expand(8);
                            canvas.invalidate();
                            break;
                        case 10:
                            canvas.selectionManager.shrink(8);
                            canvas.invalidate();
                            break;
                        case 11:
                            canvas.selectionManager.selectAll();
                            canvas.invalidate();
                            break;
                    }
                })
                .create();
        dialog.show();
        styleDialog(dialog);
    }

    private void showShapeDialog(DrawCanvas canvas) {
        String[] shapes = {"Line", "Rectangle", "Rounded Rectangle", "Circle", "Ellipse", "Triangle", "Polygon (Sides)", "Arrow", "Star (Points)"};
        AlertDialog dialog = new AlertDialog.Builder(canvas.getContext(), AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Shape Types")
                .setItems(shapes, (d, which) -> {
                    ShapeTool.Type type = ShapeTool.Type.LINE;
                    switch (which) {
                        case 0: type = ShapeTool.Type.LINE; break;
                        case 1: type = ShapeTool.Type.RECTANGLE; break;
                        case 2: type = ShapeTool.Type.ROUNDED_RECTANGLE; break;
                        case 3: type = ShapeTool.Type.CIRCLE; break;
                        case 4: type = ShapeTool.Type.ELLIPSE; break;
                        case 5: type = ShapeTool.Type.TRIANGLE; break;
                        case 6: type = ShapeTool.Type.POLYGON; break;
                        case 7: type = ShapeTool.Type.ARROW; break;
                        case 8: type = ShapeTool.Type.STAR; break;
                    }
                    canvas.shapeTool.setShapeType(type);
                    Toast.makeText(canvas.getContext(), "Shape set to: " + type.name(), Toast.LENGTH_SHORT).show();
                })
                .create();
        dialog.show();
        styleDialog(dialog);
    }

    private void showFillDialog(DrawCanvas canvas) {
        AlertDialog.Builder builder = new AlertDialog.Builder(canvas.getContext(), AlertDialog.THEME_DEVICE_DEFAULT_DARK);
        builder.setTitle("Bucket Fill Settings");

        View view = LayoutInflater.from(canvas.getContext()).inflate(R.layout.dialog_fill_settings, null);
        SeekBar sbTolerance = view.findViewById(R.id.sbFillTolerance);
        TextView tvTolerance = view.findViewById(R.id.tvFillToleranceVal);
        CheckBox cbContiguous = view.findViewById(R.id.cbFillContiguous);
        CheckBox cbWholeLayer = view.findViewById(R.id.cbFillWholeLayer);

        sbTolerance.setProgress(canvas.fillTool.getTolerance());
        tvTolerance.setText(canvas.fillTool.getTolerance() + "%");
        cbContiguous.setChecked(canvas.fillTool.isContiguous());
        cbWholeLayer.setChecked(canvas.fillTool.isFillWholeLayer());

        sbTolerance.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                canvas.fillTool.setTolerance(progress);
                tvTolerance.setText(progress + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        cbContiguous.setOnCheckedChangeListener((btn, checked) -> canvas.fillTool.setContiguous(checked));
        cbWholeLayer.setOnCheckedChangeListener((btn, checked) -> canvas.fillTool.setFillWholeLayer(checked));

        builder.setView(view);
        builder.setPositiveButton("OK", null);
        AlertDialog dialog = builder.create();
        dialog.show();
        styleDialog(dialog);
    }

    private void showGradientDialog(DrawCanvas canvas) {
        String[] types = {"Linear Gradient", "Radial Gradient", "Sweep Angle Gradient", "Diamond Gradient"};
        AlertDialog dialog = new AlertDialog.Builder(canvas.getContext(), AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Gradient Type")
                .setItems(types, (d, which) -> {
                    GradientTool.Type type = GradientTool.Type.LINEAR;
                    switch (which) {
                        case 0: type = GradientTool.Type.LINEAR; break;
                        case 1: type = GradientTool.Type.RADIAL; break;
                        case 2: type = GradientTool.Type.ANGLE; break;
                        case 3: type = GradientTool.Type.DIAMOND; break;
                    }
                    canvas.gradientTool.setGradientType(type);
                    Toast.makeText(canvas.getContext(), "Gradient set to: " + type.name(), Toast.LENGTH_SHORT).show();
                })
                .create();
        dialog.show();
        styleDialog(dialog);
    }

    private void showTextDialog(DrawCanvas canvas) {
        AlertDialog.Builder builder = new AlertDialog.Builder(canvas.getContext(), AlertDialog.THEME_DEVICE_DEFAULT_DARK);
        builder.setTitle("Insert / Edit Text");

        android.widget.EditText input = new android.widget.EditText(canvas.getContext());
        input.setText(canvas.textTool.getText());
        input.setTextColor(Color.WHITE);
        builder.setView(input);

        builder.setPositiveButton("Commit", (d, which) -> {
            canvas.textTool.setText(input.getText().toString());
            canvas.textTool.bakeText();
        });
        builder.setNegativeButton("Cancel", null);
        AlertDialog dialog = builder.create();
        dialog.show();
        styleDialog(dialog);
    }

    private void showSymmetryDialog(DrawCanvas canvas) {
        String[] options = {"None", "Horizontal Mirror", "Vertical Mirror", "Two-Axis Mirror", "Radial symmetry", "Kaleidoscope symmetry"};
        AlertDialog dialog = new AlertDialog.Builder(canvas.getContext(), AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Symmetry Mirror")
                .setItems(options, (d, which) -> {
                    SymmetryManager.Type type = SymmetryManager.Type.NONE;
                    switch (which) {
                        case 0: type = SymmetryManager.Type.NONE; break;
                        case 1: type = SymmetryManager.Type.HORIZONTAL; break;
                        case 2: type = SymmetryManager.Type.VERTICAL; break;
                        case 3: type = SymmetryManager.Type.TWO_AXIS; break;
                        case 4: type = SymmetryManager.Type.RADIAL; break;
                        case 5: type = SymmetryManager.Type.KALEIDOSCOPE; break;
                    }
                    canvas.symmetryManager.setType(type);
                    canvas.invalidate();
                    Toast.makeText(canvas.getContext(), "Symmetry Mode: " + type.name(), Toast.LENGTH_SHORT).show();
                })
                .create();
        dialog.show();
        styleDialog(dialog);
    }

    private void showRulerDialog(DrawCanvas canvas) {
        String[] options = {"None", "Straight Line Ruler", "Curved Bezier Ruler", "Parallel Lines Ruler", "Perspective Vanishing Point Ruler", "Circle Ruler"};
        AlertDialog dialog = new AlertDialog.Builder(canvas.getContext(), AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Snapping Rulers")
                .setItems(options, (d, which) -> {
                    RulerManager.Type type = RulerManager.Type.NONE;
                    switch (which) {
                        case 0: type = RulerManager.Type.NONE; break;
                        case 1: type = RulerManager.Type.STRAIGHT_LINE; break;
                        case 2: type = RulerManager.Type.CURVE; break;
                        case 3: type = RulerManager.Type.PARALLEL; break;
                        case 4: type = RulerManager.Type.PERSPECTIVE; break;
                        case 5: type = RulerManager.Type.CIRCLE; break;
                    }
                    if (canvas.rulerManager != null) {
                        canvas.rulerManager.setType(type);
                    }
                    canvas.invalidate();
                    Toast.makeText(canvas.getContext(), "Ruler snapping: " + type.name(), Toast.LENGTH_SHORT).show();
                })
                .create();
        dialog.show();
        styleDialog(dialog);
    }

    private void showGridDialog(DrawCanvas canvas) {
        AlertDialog.Builder builder = new AlertDialog.Builder(canvas.getContext(), AlertDialog.THEME_DEVICE_DEFAULT_DARK);
        builder.setTitle("Grid Guidelines Settings");

        View view = LayoutInflater.from(canvas.getContext()).inflate(R.layout.dialog_grid_settings, null);
        SeekBar sbSpacing = view.findViewById(R.id.sbGridSpacing);
        TextView tvSpacing = view.findViewById(R.id.tvGridSpacingVal);
        CheckBox cbSnap = view.findViewById(R.id.cbGridSnap);
        TextView tvGridType = view.findViewById(R.id.tvGridType);

        sbSpacing.setProgress(canvas.gridSpacing);
        tvSpacing.setText(canvas.gridSpacing + " px");
        cbSnap.setChecked(canvas.snapToGrid);
        
        switch (canvas.activeGrid) {
            case NONE: tvGridType.setText("Grid Type: NONE"); break;
            case SQUARE: tvGridType.setText("Grid Type: SQUARE"); break;
            case ISOMETRIC: tvGridType.setText("Grid Type: ISOMETRIC"); break;
        }

        sbSpacing.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                canvas.gridSpacing = Math.max(10, progress);
                tvSpacing.setText(canvas.gridSpacing + " px");
                canvas.invalidate();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        cbSnap.setOnCheckedChangeListener((btn, checked) -> canvas.snapToGrid = checked);

        view.findViewById(R.id.btnGridNone).setOnClickListener(v -> {
            canvas.activeGrid = DrawCanvas.GridType.NONE;
            tvGridType.setText("Grid Type: NONE");
            canvas.invalidate();
        });
        view.findViewById(R.id.btnGridSquare).setOnClickListener(v -> {
            canvas.activeGrid = DrawCanvas.GridType.SQUARE;
            tvGridType.setText("Grid Type: SQUARE");
            canvas.invalidate();
        });
        view.findViewById(R.id.btnGridIso).setOnClickListener(v -> {
            canvas.activeGrid = DrawCanvas.GridType.ISOMETRIC;
            tvGridType.setText("Grid Type: ISOMETRIC");
            canvas.invalidate();
        });

        builder.setView(view);
        builder.setPositiveButton("Close", null);
        AlertDialog dialog = builder.create();
        dialog.show();
        styleDialog(dialog);
    }

    private void showCanvasNavDialog(DrawCanvas canvas) {
        String[] options = {"Rotate Left (90°)", "Rotate Right (90°)", "Mirror Canvas (H)", "Flip Canvas (V)", "Reset view"};
        AlertDialog dialog = new AlertDialog.Builder(canvas.getContext(), AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Canvas Navigation Control")
                .setItems(options, (d, which) -> {
                    switch (which) {
                        case 0: canvas.rotateCanvas(-90f); break;
                        case 1: canvas.rotateCanvas(90f); break;
                        case 2: canvas.mirrorCanvas(); break;
                        case 3: canvas.flipCanvas(); break;
                        case 4: canvas.resetView(); break;
                    }
                })
                .create();
        dialog.show();
        styleDialog(dialog);
    }

    private void styleDialog(AlertDialog dialog) {
        if (dialog != null && dialog.getWindow() != null) {
            android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
            gd.setColor(Color.parseColor("#E6121212")); // Translucent dark surface
            gd.setCornerRadius(48); // Curved corners
            dialog.getWindow().setBackgroundDrawable(gd);

            android.view.WindowManager.LayoutParams lp = dialog.getWindow().getAttributes();
            lp.width = (int) (dialog.getContext().getResources().getDisplayMetrics().widthPixels * 0.85);
            dialog.getWindow().setAttributes(lp);
        }
    }

    @NonNull
    @Override
    public android.app.Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        android.app.Dialog dialog = super.onCreateDialog(savedInstanceState);
        dialog.setOnShowListener(dialogInterface -> {
            com.google.android.material.bottomsheet.BottomSheetDialog bottomSheetDialog = (com.google.android.material.bottomsheet.BottomSheetDialog) dialogInterface;
            View bottomSheet = bottomSheetDialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                bottomSheet.setBackgroundColor(Color.TRANSPARENT);
            }
        });
        return dialog;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}

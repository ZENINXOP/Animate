package com.animate.ui;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.GridLayout;
import androidx.annotation.NonNull;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import com.animate.R;
import com.animate.databinding.ActivityMainBinding;
import com.animate.engine.BrushManager;
import com.animate.engine.DrawCanvas;
import com.animate.model.Brush;
import com.animate.model.BrushInfo;
import com.animate.model.DrawingLayer;
import com.animate.model.Project;
import com.animate.model.ToolType;
import com.animate.utils.ProjectManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.animate.utils.CardAnimationHelper;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private Project currentProject;

    // Eyedropper mode state
    public boolean isEyedropperMode = false;

    private final ActivityResultLauncher<Intent> activityResultLauncherExport = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                            if (os != null) {
                                Bitmap bitmap = binding.drawCanvas.toBitmap();
                                bitmap.compress(Bitmap.CompressFormat.PNG, 100, os);
                                Toast.makeText(this, "Exported successfully", Toast.LENGTH_SHORT).show();
                            }
                        } catch (IOException e) {
                            e.printStackTrace();
                            Toast.makeText(this, "Export failed", Toast.LENGTH_SHORT).show();
                        }
                    }
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Make drawing canvas fully immersive (hide status/notification bar)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        androidx.core.view.WindowInsetsControllerCompat controller = 
                new androidx.core.view.WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView());
        controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars());
        controller.setSystemBarsBehavior(androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);

        // Circular Undo/Redo controls
        binding.btnUndo.setOnClickListener(v -> binding.drawCanvas.undo());
        binding.btnRedo.setOnClickListener(v -> binding.drawCanvas.redo());

        // Card exit tool action
        binding.cardDoneAction.setOnClickListener(v -> {
            setTool(ToolType.PAINT);
            closeAllCards();
        });

        // Initialize new ibis Paint style UI and actions
        initNewUI();

        // Load project from extra
        String projectId = getIntent().getStringExtra("projectId");
        if (projectId != null) {
            currentProject = ProjectManager.getProject(this, projectId);
            if (currentProject != null) {
                binding.drawCanvas.documentSize.set(currentProject.getWidth(), currentProject.getHeight());

                SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
                prefs.edit()
                        .putString("documentWidth", String.valueOf((int) currentProject.getWidth()))
                        .putString("documentHeight", String.valueOf((int) currentProject.getHeight()))
                        .apply();

                String svgContent = ProjectManager.loadProjectSVG(this, projectId);
                if (svgContent != null && !svgContent.isEmpty()) {
                    binding.drawCanvas.loadFileFromContent(svgContent);
                } else {
                    binding.drawCanvas.initDefaultLayer();
                }
            }
        }

        binding.drawCanvas.setOnCanvasUpdateListener(this::updateUndoRedoButtonsState);

        binding.topBar.setOnTouchListener((v, event) -> true);
        binding.bottomBar.setOnTouchListener((v, event) -> true);

        // Load saved configurations (per-project if available, otherwise global)
        SharedPreferences sharedPrefs = PreferenceManager.getDefaultSharedPreferences(this);
        String prefix = (projectId != null) ? projectId : "global";
        
        binding.drawCanvas.paintTool.getActiveBrush().loadFromPreferences(sharedPrefs, prefix + "_paint_brush");
        binding.drawCanvas.eraserTool.getActiveBrush().loadFromPreferences(sharedPrefs, prefix + "_eraser_brush");

        // Load project-specific colors
        int strokeColor = sharedPrefs.getInt(prefix + "_strokeColor", Color.BLACK);
        int fillColor = sharedPrefs.getInt(prefix + "_fillColor", 0x10000000);
        binding.drawCanvas.documentColor = sharedPrefs.getInt(prefix + "_documentColor", Color.WHITE);

        // Sync to global prefs cache
        sharedPrefs.edit()
                .putInt("strokeColor", strokeColor)
                .putInt("fillColor", fillColor)
                .apply();

        // Set default tool to brush
        setTool(ToolType.PAINT);

        // Setup bottom bar colors indicators
        updateBottomBarColors(fillColor, strokeColor);
    }

    public DrawCanvas getCanvas() {
        return binding.drawCanvas;
    }

    public String getProjectId() {
        return currentProject != null ? currentProject.getId() : null;
    }

    public void startEyedropperMode() {
        isEyedropperMode = true;
        Toast.makeText(this, "Tap on canvas to pick color", Toast.LENGTH_SHORT).show();
    }

    public void stopEyedropperMode() {
        isEyedropperMode = false;
        Toast.makeText(this, "Color picked", Toast.LENGTH_SHORT).show();
    }

    public void openBrushBrowser() {
        BrushBrowserBottomSheet sheet = new BrushBrowserBottomSheet();
        sheet.setOnBrushSelectedListener(this::onBrushSelected);
        sheet.show(getSupportFragmentManager(), BrushBrowserBottomSheet.TAG);
    }

    public void onBrushSelected(BrushInfo brushInfo) {
        binding.drawCanvas.paintTool.loadBrushInfo(brushInfo);
    }

    private void updateUndoRedoButtonsState() {
        boolean canUndo = binding.drawCanvas.canUndo();
        boolean canRedo = binding.drawCanvas.canRedo();

        binding.btnUndo.setEnabled(canUndo);
        binding.btnUndo.setAlpha(canUndo ? 1.0f : 0.3f);

        binding.btnRedo.setEnabled(canRedo);
        binding.btnRedo.setAlpha(canRedo ? 1.0f : 0.3f);
    }

    public void updateBottomBarColors(int fillColor, int strokeColor) {
        updateColorSelectorButtonColor(strokeColor);
    }

    private void updateColorSelectorButtonColor(int color) {
        float density = getResources().getDisplayMetrics().density;
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        gd.setCornerRadius(6 * density);
        gd.setColor(color);
        gd.setStroke((int) (1 * density), Color.parseColor("#44FFFFFF"));
        binding.btnColorSelector.setBackground(gd);
    }

    public void setCanvasSize(float x, float y) {
        binding.drawCanvas.documentSize.set(x, y);
        binding.drawCanvas.centerDocument();
        binding.drawCanvas.invalidate();
    }

    public DrawCanvas getDrawCanvas() {
        return binding.drawCanvas;
    }

    private final ActivityResultLauncher<Intent> activityResultLauncherMaterials = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        try {
                            Bitmap bitmap = android.provider.MediaStore.Images.Media.getBitmap(getContentResolver(), uri);
                            if (bitmap != null) {
                                binding.drawCanvas.addLayerWithBitmap(bitmap);
                                updateLayersUI();
                                Toast.makeText(this, "Imported image to new layer", Toast.LENGTH_SHORT).show();
                            }
                        } catch (Exception e) {
                            e.printStackTrace();
                            Toast.makeText(this, "Failed to import image", Toast.LENGTH_SHORT).show();
                        }
                    }
                }
            }
    );

    public void setTool(ToolType tool) {
        binding.drawCanvas.setTool(tool);
        updateToolSelectionUI(tool);
    }

    private void updateToolSelectionUI(ToolType tool) {
        boolean isToolboxTool = (tool != ToolType.PAINT && tool != ToolType.ERASER && tool != ToolType.NONE);
        binding.cardDoneAction.setVisibility(isToolboxTool ? View.VISIBLE : View.GONE);

        if (tool == ToolType.PAINT) {
            binding.btnToolSwap.setImageResource(R.drawable.ic_brush);
        } else if (tool == ToolType.ERASER) {
            binding.btnToolSwap.setImageResource(R.drawable.ic_eraser);
        } else {
            binding.btnToolSwap.setImageResource(R.drawable.ic_brush);
        }

        int activeColor = Color.parseColor("#4A90D9");
        int inactiveColor = Color.WHITE;
        binding.btnToolSelector.setColorFilter(isToolboxTool ? activeColor : inactiveColor);

        // Highlight the active pen/eraser icon
        if (tool == ToolType.PAINT || tool == ToolType.ERASER) {
            binding.btnToolSwap.setColorFilter(activeColor);
        } else {
            binding.btnToolSwap.setColorFilter(inactiveColor);
        }

        Brush b = getActiveBrush();
        if (b != null) {
            binding.sbBrushSize.setProgress((int) (b.getSize() - 1));
            binding.tvBrushSizeVal.setText(String.format(Locale.US, "%.1f", b.getSize()));
            binding.sbBrushOpacity.setProgress((int) (b.getOpacity() * 100));
            binding.tvBrushOpacityVal.setText(String.valueOf((int) (b.getOpacity() * 100)));
            binding.btnBrushPreviewCircle.setText(String.format(Locale.US, "%.1f", b.getSize()));
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private void initNewUI() {
        binding.cardToolSelector.post(() -> {
            if (binding.cardToolSelector.getChildCount() > 0) {
                binding.cardToolSelector.getChildAt(0).setBackground(null);
            }
        });
        binding.cardColorPicker.post(() -> {
            if (binding.cardColorPicker.getChildCount() > 0) {
                binding.cardColorPicker.getChildAt(0).setBackground(null);
            }
        });
        binding.cardLayers.post(() -> {
            if (binding.cardLayers.getChildCount() > 0) {
                binding.cardLayers.getChildAt(0).setBackground(null);
            }
        });

        // Canvas touch listener - close any open menus when touching the canvas
        binding.drawCanvas.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN && hasAnyCardOpen()) {
                closeAllCards();
            }
            return false; // always let canvas handle drawing/scrolling
        });

        setupSliders();

        binding.btnToolSwap.setOnClickListener(v -> {
            if (binding.drawCanvas.getTool() == binding.drawCanvas.paintTool) {
                setTool(ToolType.ERASER);
            } else {
                setTool(ToolType.PAINT);
            }
        });

        binding.btnToolSelector.setOnClickListener(v -> {
            toggleCard(binding.cardToolSelector);
            if (binding.cardToolSelector.getVisibility() == View.VISIBLE) {
                highlightCurrentTool();
            }
        });

        binding.btnBrushPreviewCircle.setOnClickListener(v -> openBrushBrowser());

        binding.btnColorSelector.setOnClickListener(v -> toggleCard(binding.cardColorPicker));

        binding.btnCollapseSliders.setOnClickListener(v -> {
            if (binding.layoutSliders.getVisibility() == View.VISIBLE) {
                binding.layoutSliders.setVisibility(View.GONE);
                binding.btnCollapseSliders.setImageResource(R.drawable.ic_arrow_up);
            } else {
                binding.layoutSliders.setVisibility(View.VISIBLE);
                binding.btnCollapseSliders.setImageResource(R.drawable.ic_arrow_down);
            }
        });

        binding.btnLayersPanel.setOnClickListener(v -> {
            toggleCard(binding.cardLayers);
            updateLayersUI();
        });

        // Pen/Eraser toggle button (rightmost in bottom bar)
        // Menu button (three dots)
        binding.btnMenuPanel.setOnClickListener(v -> toggleCard(binding.cardMenuSettings));

        setupToolboxCard();
        setupColorPickerCard();
        setupLayersCard();
        setupMenuCard();
        setupTopBarMenus();
    }

    private View[] getAllCards() {
        return new View[] {
            binding.cardToolSelector, 
            binding.cardColorPicker, 
            binding.cardLayers, 
            binding.cardMenuSettings,
            binding.cardRulerMenu,
            binding.cardSelectionMenu,
            binding.cardStabilizerMenu,
            binding.cardDisplaySettingsMenu
        };
    }

    private boolean hasAnyCardOpen() {
        for (View c : getAllCards()) {
            if (c.getVisibility() == View.VISIBLE) {
                return true;
            }
        }
        return false;
    }

    private void closeAllCards() {
        for (View c : getAllCards()) {
            if (c.getVisibility() == View.VISIBLE) {
                CardAnimationHelper.hideCard(c);
            }
        }
    }

    private void toggleCard(View card) {
        boolean wasVisible = card.getVisibility() == View.VISIBLE;
        closeAllCards();
        if (!wasVisible) {
            CardAnimationHelper.showCard(card);
        }
    }

    private void setupSliders() {
        SeekBar sbSize = binding.sbBrushSize;
        SeekBar sbOpacity = binding.sbBrushOpacity;

        sbSize.setMax(199);
        
        Brush activeBrush = getActiveBrush();
        if (activeBrush != null) {
            sbSize.setProgress((int) (activeBrush.getSize() - 1));
            binding.tvBrushSizeVal.setText(String.format(Locale.US, "%.1f", activeBrush.getSize()));
            sbOpacity.setProgress((int) (activeBrush.getOpacity() * 100));
            binding.tvBrushOpacityVal.setText(String.valueOf((int) (activeBrush.getOpacity() * 100)));
            binding.btnBrushPreviewCircle.setText(String.format(Locale.US, "%.1f", activeBrush.getSize()));
        }

        binding.btnBrushSizeMinus.setOnClickListener(v -> {
            int progress = sbSize.getProgress();
            if (progress > 0) sbSize.setProgress(progress - 1);
        });
        binding.btnBrushSizePlus.setOnClickListener(v -> {
            int progress = sbSize.getProgress();
            if (progress < sbSize.getMax()) sbSize.setProgress(progress + 1);
        });

        binding.btnBrushOpacityMinus.setOnClickListener(v -> {
            int progress = sbOpacity.getProgress();
            if (progress > 0) sbOpacity.setProgress(progress - 5);
        });
        binding.btnBrushOpacityPlus.setOnClickListener(v -> {
            int progress = sbOpacity.getProgress();
            if (progress < sbOpacity.getMax()) sbOpacity.setProgress(progress + 5);
        });

        sbSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float size = progress + 1;
                binding.tvBrushSizeVal.setText(String.format(Locale.US, "%.1f", size));
                binding.btnBrushPreviewCircle.setText(String.format(Locale.US, "%.1f", size));
                Brush b = getActiveBrush();
                if (b != null) b.setSize(size);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        sbOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float opacity = progress / 100f;
                binding.tvBrushOpacityVal.setText(String.valueOf(progress));
                Brush b = getActiveBrush();
                if (b != null) b.setOpacity(opacity);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private Brush getActiveBrush() {
        if (binding.drawCanvas.getTool() == binding.drawCanvas.eraserTool) {
            return binding.drawCanvas.eraserTool.getActiveBrush();
        }
        return binding.drawCanvas.paintTool.getActiveBrush();
    }

    private void setupToolboxCard() {
        View toolbox = binding.cardToolSelector;
        toolbox.findViewById(R.id.toolBrush).setOnClickListener(v -> {
            setTool(ToolType.PAINT);
            highlightActiveTool(R.id.toolBrush);
        });
        toolbox.findViewById(R.id.toolEraser).setOnClickListener(v -> {
            setTool(ToolType.ERASER);
            highlightActiveTool(R.id.toolEraser);
        });
        toolbox.findViewById(R.id.toolSelect).setOnClickListener(v -> {
            binding.drawCanvas.setTool(ToolType.SELECT);
            updateToolSelectionUI(ToolType.SELECT);
            highlightActiveTool(R.id.toolSelect);
            binding.cardSelectionMenu.setVisibility(View.VISIBLE);
        });
        toolbox.findViewById(R.id.toolTransform).setOnClickListener(v -> {
            binding.drawCanvas.setTool(ToolType.TRANSFORM);
            updateToolSelectionUI(ToolType.TRANSFORM);
            highlightActiveTool(R.id.toolTransform);
        });
        toolbox.findViewById(R.id.toolShape).setOnClickListener(v -> {
            binding.drawCanvas.setTool(ToolType.SHAPE);
            updateToolSelectionUI(ToolType.SHAPE);
            highlightActiveTool(R.id.toolShape);
            binding.cardStabilizerMenu.setVisibility(View.VISIBLE);
        });
        toolbox.findViewById(R.id.toolFill).setOnClickListener(v -> {
            binding.drawCanvas.setTool(ToolType.FILL);
            updateToolSelectionUI(ToolType.FILL);
            highlightActiveTool(R.id.toolFill);
        });

        toolbox.findViewById(R.id.toolText).setOnClickListener(v -> {
            binding.drawCanvas.setTool(ToolType.TEXT);
            updateToolSelectionUI(ToolType.TEXT);
            highlightActiveTool(R.id.toolText);
        });
        toolbox.findViewById(R.id.toolSymmetry).setOnClickListener(v -> {
            highlightActiveTool(R.id.toolSymmetry);
            binding.cardRulerMenu.setVisibility(View.VISIBLE);
        });
        toolbox.findViewById(R.id.toolRuler).setOnClickListener(v -> {
            highlightActiveTool(R.id.toolRuler);
            binding.cardRulerMenu.setVisibility(View.VISIBLE);
        });
        toolbox.findViewById(R.id.toolGrid).setOnClickListener(v -> {
            highlightActiveTool(R.id.toolGrid);
            binding.cardDisplaySettingsMenu.setVisibility(View.VISIBLE);
        });
        toolbox.findViewById(R.id.toolCanvasView).setOnClickListener(v -> {
            highlightActiveTool(R.id.toolCanvasView);
            binding.cardDisplaySettingsMenu.setVisibility(View.VISIBLE);
        });
    }

    private void highlightCurrentTool() {
        ToolType current = binding.drawCanvas.getToolType();
        int activeId;
        switch (current) {
            case TRANSFORM: activeId = R.id.toolTransform; break;
            case SELECT: activeId = R.id.toolSelect; break;
            case PAINT: activeId = R.id.toolBrush; break;
            case ERASER: activeId = R.id.toolEraser; break;
            case SHAPE: activeId = R.id.toolShape; break;
            case FILL: activeId = R.id.toolFill; break;
            case TEXT: activeId = R.id.toolText; break;
            default: activeId = R.id.toolBrush; break;
        }
        highlightActiveTool(activeId);
    }

    private void highlightActiveTool(int activeId) {
        View toolbox = binding.cardToolSelector;
        int[] toolIds = {
            R.id.toolTransform, R.id.toolSelect, R.id.toolBrush, R.id.toolEraser,
            R.id.toolSymmetry, R.id.toolRuler, R.id.toolShape, R.id.toolFill,
            R.id.toolText, R.id.toolEyedropper, R.id.toolCanvasView, R.id.toolGrid
        };
        for (int id : toolIds) {
            View item = toolbox.findViewById(id);
            if (item instanceof ViewGroup) {
                item.setBackgroundResource(id == activeId ? R.drawable.bg_tool_selected : R.drawable.bg_tool_item);
                ViewGroup group = (ViewGroup) item;
                for (int i = 0; i < group.getChildCount(); i++) {
                    View child = group.getChildAt(i);
                    if (child instanceof ImageView) {
                        ((ImageView) child).setColorFilter(id == activeId ? Color.parseColor("#4A90D9") : Color.parseColor("#AAAAAA"));
                    } else if (child instanceof TextView) {
                        ((TextView) child).setTextColor(id == activeId ? Color.parseColor("#4A90D9") : Color.parseColor("#AAAAAA"));
                    }
                }
            }
        }
    }

    private void setupColorPickerCard() {
        View card = binding.cardColorPicker;
        com.animate.ui.HsvColorWheelView colorWheel = card.findViewById(R.id.colorWheel);
        View viewColorPreviewPrev = card.findViewById(R.id.viewColorPreviewPrev);
        View viewColorPreviewNew = card.findViewById(R.id.viewColorPreviewNew);
        EditText etHexCode = card.findViewById(R.id.etHexCode);
        ImageButton btnEyedropper = card.findViewById(R.id.btnEyedropper);

        SeekBar sbRed = card.findViewById(R.id.sbRed);
        SeekBar sbGreen = card.findViewById(R.id.sbGreen);
        SeekBar sbBlue = card.findViewById(R.id.sbBlue);
        TextView tvRedValue = card.findViewById(R.id.tvRedValue);
        TextView tvGreenValue = card.findViewById(R.id.tvGreenValue);
        TextView tvBlueValue = card.findViewById(R.id.tvBlueValue);

        // Tab Views
        View layoutPaletteTab = card.findViewById(R.id.layoutPaletteTab);
        View layoutRgbTab = card.findViewById(R.id.layoutRgbTab);
        View layoutHsbTab = card.findViewById(R.id.layoutHsbTab);

        View tabPalette = card.findViewById(R.id.tabPalette);
        View tabRgb = card.findViewById(R.id.tabRgb);
        View tabHsb = card.findViewById(R.id.tabHsb);

        ImageView ivTabPalette = card.findViewById(R.id.ivTabPalette);
        TextView tvTabPalette = card.findViewById(R.id.tvTabPalette);
        ImageView ivTabRgb = card.findViewById(R.id.ivTabRgb);
        TextView tvTabRgb = card.findViewById(R.id.tvTabRgb);
        ImageView ivTabHsb = card.findViewById(R.id.ivTabHsb);
        TextView tvTabHsb = card.findViewById(R.id.tvTabHsb);

        // Swatch Grid
        GridLayout gridSwatches = card.findViewById(R.id.gridSwatches);

        // Opacity Slider Controls
        SeekBar sbColorOpacity = card.findViewById(R.id.sbColorOpacity);
        TextView tvColorOpacityVal = card.findViewById(R.id.tvColorOpacityVal);
        ImageButton btnColorOpacityMinus = card.findViewById(R.id.btnColorOpacityMinus);
        ImageButton btnColorOpacityPlus = card.findViewById(R.id.btnColorOpacityPlus);

        int initialColor = binding.drawCanvas.paintTool.getStrokeColor();
        colorWheel.setColor(initialColor);
        viewColorPreviewPrev.setBackgroundColor(initialColor);
        viewColorPreviewNew.setBackgroundColor(initialColor);
        updateColorDisplay(initialColor);
        updateColorSelectorButtonColor(initialColor);

        // Tab switching logic
        java.lang.Runnable updateTabSelection = () -> {
            int activeColor = Color.parseColor("#2196F3");
            int inactiveColor = Color.WHITE;

            ivTabPalette.setColorFilter(layoutPaletteTab.getVisibility() == View.VISIBLE ? activeColor : inactiveColor);
            tvTabPalette.setTextColor(layoutPaletteTab.getVisibility() == View.VISIBLE ? activeColor : inactiveColor);

            ivTabRgb.setColorFilter(layoutRgbTab.getVisibility() == View.VISIBLE ? activeColor : inactiveColor);
            tvTabRgb.setTextColor(layoutRgbTab.getVisibility() == View.VISIBLE ? activeColor : inactiveColor);

            ivTabHsb.setColorFilter(layoutHsbTab.getVisibility() == View.VISIBLE ? activeColor : inactiveColor);
            tvTabHsb.setTextColor(layoutHsbTab.getVisibility() == View.VISIBLE ? activeColor : inactiveColor);
        };

        tabPalette.setOnClickListener(v -> {
            layoutPaletteTab.setVisibility(View.VISIBLE);
            layoutRgbTab.setVisibility(View.GONE);
            layoutHsbTab.setVisibility(View.GONE);
            updateTabSelection.run();
        });

        tabRgb.setOnClickListener(v -> {
            layoutPaletteTab.setVisibility(View.GONE);
            layoutRgbTab.setVisibility(View.VISIBLE);
            layoutHsbTab.setVisibility(View.GONE);
            updateTabSelection.run();
        });

        tabHsb.setOnClickListener(v -> {
            layoutPaletteTab.setVisibility(View.GONE);
            layoutRgbTab.setVisibility(View.GONE);
            layoutHsbTab.setVisibility(View.VISIBLE);
            updateTabSelection.run();
        });

        // Initialize Swatches Grid
        int[] paletteColors = {
            Color.parseColor("#000000"), Color.parseColor("#FFFFFF"), Color.parseColor("#FF0000"), Color.parseColor("#FF7F00"),
            Color.parseColor("#FFFF00"), Color.parseColor("#7FFF00"), Color.parseColor("#00FF00"), Color.parseColor("#00FF7F"),
            Color.parseColor("#00FFFF"), Color.parseColor("#007FFF"), Color.parseColor("#0000FF"), Color.parseColor("#7F00FF"),
            Color.parseColor("#FF00FF"), Color.parseColor("#FF007F"), Color.parseColor("#FFA07A"), Color.parseColor("#FFDAB9"),
            Color.parseColor("#800000"), Color.parseColor("#8B4513"), Color.parseColor("#808000"), Color.parseColor("#008000"),
            Color.parseColor("#000080"), Color.parseColor("#800080"), Color.parseColor("#404040"), Color.parseColor("#C0C0C0")
        };

        gridSwatches.removeAllViews();
        int itemSize = (int) (40 * getResources().getDisplayMetrics().density);
        int marginSize = (int) (4 * getResources().getDisplayMetrics().density);

        for (int color : paletteColors) {
            View swatch = new View(this);
            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = itemSize;
            params.height = itemSize;
            params.setMargins(marginSize, marginSize, marginSize, marginSize);
            swatch.setLayoutParams(params);

            android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
            gd.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
            gd.setCornerRadius(8 * getResources().getDisplayMetrics().density);
            gd.setColor(color);
            gd.setStroke(1, Color.parseColor("#33FFFFFF"));
            swatch.setBackground(gd);

            swatch.setOnClickListener(v -> {
                viewColorPreviewNew.setBackgroundColor(color);
                colorWheel.setColor(color);
                updateColorSelectorButtonColor(color);
                binding.drawCanvas.paintTool.setStrokeColor(color);
                binding.drawCanvas.shapeTool.setStrokeColor(color);
                binding.drawCanvas.textTool.setTextColor(color);
                updateColorDisplay(color);
            });
            gridSwatches.addView(swatch);
        }

        // HSV Color Wheel Listener
        colorWheel.setOnColorChangeListener(color -> {
            viewColorPreviewNew.setBackgroundColor(color);
            updateColorSelectorButtonColor(color);
            binding.drawCanvas.paintTool.setStrokeColor(color);
            binding.drawCanvas.shapeTool.setStrokeColor(color);
            binding.drawCanvas.textTool.setTextColor(color);
            updateColorDisplay(color);
        });

        // RGB SeekBar Listeners
        SeekBar.OnSeekBarChangeListener rgbListener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    int r = sbRed.getProgress();
                    int g = sbGreen.getProgress();
                    int b = sbBlue.getProgress();
                    int color = Color.rgb(r, g, b);
                    colorWheel.setColor(color);
                    viewColorPreviewNew.setBackgroundColor(color);
                    updateColorSelectorButtonColor(color);
                    binding.drawCanvas.paintTool.setStrokeColor(color);
                    binding.drawCanvas.shapeTool.setStrokeColor(color);
                    binding.drawCanvas.textTool.setTextColor(color);
                    tvRedValue.setText(String.valueOf(r));
                    tvGreenValue.setText(String.valueOf(g));
                    tvBlueValue.setText(String.valueOf(b));
                    etHexCode.setText(String.format("#%06X", (0xFFFFFF & color)));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        };
        sbRed.setOnSeekBarChangeListener(rgbListener);
        sbGreen.setOnSeekBarChangeListener(rgbListener);
        sbBlue.setOnSeekBarChangeListener(rgbListener);

        // Opacity Slider Listeners
        sbColorOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvColorOpacityVal.setText(progress + "%");
                Brush activeBrush = getActiveBrush();
                if (activeBrush != null) {
                    activeBrush.setOpacity(progress / 100.0f);
                    binding.sbBrushOpacity.setProgress(progress);
                    binding.tvBrushOpacityVal.setText(String.valueOf(progress));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnColorOpacityMinus.setOnClickListener(v -> {
            int progress = sbColorOpacity.getProgress();
            if (progress > 0) sbColorOpacity.setProgress(progress - 5);
        });

        btnColorOpacityPlus.setOnClickListener(v -> {
            int progress = sbColorOpacity.getProgress();
            if (progress < sbColorOpacity.getMax()) sbColorOpacity.setProgress(progress + 5);
        });

        btnEyedropper.setOnClickListener(v -> {
            startEyedropperMode();
            closeAllCards();
        });
    }

    private void updateColorDisplay(int color) {
        View card = binding.cardColorPicker;
        SeekBar sbRed = card.findViewById(R.id.sbRed);
        SeekBar sbGreen = card.findViewById(R.id.sbGreen);
        SeekBar sbBlue = card.findViewById(R.id.sbBlue);
        TextView tvRedValue = card.findViewById(R.id.tvRedValue);
        TextView tvGreenValue = card.findViewById(R.id.tvGreenValue);
        TextView tvBlueValue = card.findViewById(R.id.tvBlueValue);
        EditText etHexCode = card.findViewById(R.id.etHexCode);

        int r = Color.red(color);
        int g = Color.green(color);
        int b = Color.blue(color);

        sbRed.setProgress(r);
        sbGreen.setProgress(g);
        sbBlue.setProgress(b);

        tvRedValue.setText(String.valueOf(r));
        tvGreenValue.setText(String.valueOf(g));
        tvBlueValue.setText(String.valueOf(b));

        etHexCode.setText(String.format("#%06X", (0xFFFFFF & color)));
    }

    private void setupLayersCard() {
        View card = binding.cardLayers;
        SeekBar sbLayerOpacity = card.findViewById(R.id.sbLayerOpacity);
        TextView tvOpacityValue = card.findViewById(R.id.tvOpacityValue);

        ImageButton btnAddLayer = card.findViewById(R.id.btnAddLayer);
        btnAddLayer.setOnClickListener(v -> {
            if (binding.drawCanvas.getLayers().size() >= 8) {
                Toast.makeText(this, "Max 8 layers reached", Toast.LENGTH_SHORT).show();
                return;
            }
            binding.drawCanvas.addLayer();
            updateLayersUI();
        });

        sbLayerOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && binding.drawCanvas.getActiveLayer() != null) {
                    float opacity = progress / 100.0f;
                    binding.drawCanvas.getActiveLayer().setOpacity(opacity);
                    tvOpacityValue.setText(progress + "%");
                    binding.drawCanvas.invalidate();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        updateLayersUI();
    }

    private void updateLayersUI() {
        View card = binding.cardLayers;
        RecyclerView rvLayers = card.findViewById(R.id.rvLayers);
        SeekBar sbLayerOpacity = card.findViewById(R.id.sbLayerOpacity);
        TextView tvOpacityValue = card.findViewById(R.id.tvOpacityValue);

        if (rvLayers.getAdapter() == null) {
            rvLayers.setLayoutManager(new LinearLayoutManager(this));
        }

        List<DrawingLayer> layers = binding.drawCanvas.getLayers();
        MainActivityLayersAdapter adapter = new MainActivityLayersAdapter(layers);
        rvLayers.setAdapter(adapter);

        DrawingLayer active = binding.drawCanvas.getActiveLayer();
        if (active != null) {
            int opacityProgress = (int) (active.getOpacity() * 100);
            sbLayerOpacity.setProgress(opacityProgress);
            tvOpacityValue.setText(opacityProgress + "%");
        }

        if (binding.tvLayersCount != null) {
            binding.tvLayersCount.setText(String.valueOf(layers.size()));
        }
    }

    private void setupMenuCard() {
        binding.menuSettings.setOnClickListener(v -> {
            closeAllCards();
            SettingsBottomSheet sheet = new SettingsBottomSheet();
            sheet.show(getSupportFragmentManager(), SettingsBottomSheet.TAG);
        });

        binding.menuSaveImage.setOnClickListener(v -> {
            closeAllCards();
            triggerExport();
        });

        binding.menuSaveVideo.setOnClickListener(v -> {
            closeAllCards();
            Toast.makeText(this, "Animated Video Exporting initialized", Toast.LENGTH_SHORT).show();
        });

        binding.menuBackToGallery.setOnClickListener(v -> {
            closeAllCards();
            saveAndExit();
        });
    }

    private void setupTopBarMenus() {
        // Display Settings
        binding.btnDisplaySettings.setOnClickListener(v -> toggleCard(binding.cardDisplaySettingsMenu));
        binding.switchGrid.setChecked(binding.drawCanvas.activeGrid != DrawCanvas.GridType.NONE);
        binding.switchGrid.setOnCheckedChangeListener((btn, checked) -> {
            binding.drawCanvas.activeGrid = checked ? DrawCanvas.GridType.SQUARE : DrawCanvas.GridType.NONE;
            binding.drawCanvas.invalidate();
        });
        binding.btnGridSettings.setOnClickListener(v -> {
            closeAllCards();
            showGridDialog(binding.drawCanvas);
        });

        // Selection Menu
        binding.btnSelectionOptions.setOnClickListener(v -> toggleCard(binding.cardSelectionMenu));
        binding.menuRemoveSelection.setOnClickListener(v -> {
            binding.drawCanvas.selectionManager.deselect();
            binding.drawCanvas.invalidate();
            closeAllCards();
        });
        binding.menuInvertSelection.setOnClickListener(v -> {
            binding.drawCanvas.selectionManager.invert();
            binding.drawCanvas.invalidate();
            closeAllCards();
        });
        binding.menuClearLayer.setOnClickListener(v -> {
            DrawingLayer activeLayer = binding.drawCanvas.getActiveLayer();
            if (activeLayer != null) {
                activeLayer.getBitmap().eraseColor(Color.TRANSPARENT);
                binding.drawCanvas.invalidate();
                Toast.makeText(this, "Layer cleared", Toast.LENGTH_SHORT).show();
            }
            closeAllCards();
        });
        binding.menuSelectOpacity.setOnClickListener(v -> {
            closeAllCards();
        });
        binding.menuColorRange.setOnClickListener(v -> {
            closeAllCards();
        });
        binding.menuExpandContract.setOnClickListener(v -> {
            closeAllCards();
        });
        binding.menuCut.setOnClickListener(v -> {
            closeAllCards();
        });
        binding.menuCopy.setOnClickListener(v -> {
            closeAllCards();
        });
        binding.menuPaste.setOnClickListener(v -> {
            closeAllCards();
        });

        // Ruler Menu
        binding.btnRuler.setOnClickListener(v -> toggleCard(binding.cardRulerMenu));
        binding.btnRulerOff.setOnClickListener(v -> {
            binding.drawCanvas.rulerManager.setType(com.animate.engine.RulerManager.Type.NONE);
            binding.drawCanvas.invalidate();
            closeAllCards();
        });
        binding.btnRulerStraight.setOnClickListener(v -> {
            binding.drawCanvas.rulerManager.setType(com.animate.engine.RulerManager.Type.STRAIGHT_LINE);
            binding.drawCanvas.invalidate();
            closeAllCards();
        });
        binding.btnRulerCircle.setOnClickListener(v -> {
            binding.drawCanvas.rulerManager.setType(com.animate.engine.RulerManager.Type.CIRCLE);
            binding.drawCanvas.invalidate();
            closeAllCards();
        });
        binding.btnRulerCurve.setOnClickListener(v -> {
            binding.drawCanvas.rulerManager.setType(com.animate.engine.RulerManager.Type.CURVE);
            binding.drawCanvas.invalidate();
            closeAllCards();
        });
        binding.btnRulerParallel.setOnClickListener(v -> {
            binding.drawCanvas.rulerManager.setType(com.animate.engine.RulerManager.Type.PARALLEL);
            binding.drawCanvas.invalidate();
            closeAllCards();
        });

        binding.btnSymOff.setOnClickListener(v -> {
            binding.drawCanvas.symmetryManager.setType(com.animate.engine.SymmetryManager.Type.NONE);
            binding.drawCanvas.invalidate();
            closeAllCards();
        });
        binding.btnSymMirror.setOnClickListener(v -> {
            binding.drawCanvas.symmetryManager.setType(com.animate.engine.SymmetryManager.Type.HORIZONTAL);
            binding.drawCanvas.invalidate();
            closeAllCards();
        });
        binding.btnSymRadial.setOnClickListener(v -> {
            binding.drawCanvas.symmetryManager.setType(com.animate.engine.SymmetryManager.Type.RADIAL);
            binding.drawCanvas.invalidate();
            closeAllCards();
        });
        binding.btnSymKaleidoscope.setOnClickListener(v -> {
            binding.drawCanvas.symmetryManager.setType(com.animate.engine.SymmetryManager.Type.KALEIDOSCOPE);
            binding.drawCanvas.invalidate();
            closeAllCards();
        });

        // Stabilizer & Shapes
        binding.btnStabilizer.setOnClickListener(v -> toggleCard(binding.cardStabilizerMenu));
        binding.sbStabilizer.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                binding.tvStabilizerVal.setText(String.valueOf(progress));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        binding.btnShapeOff.setOnClickListener(v -> {
            setTool(ToolType.PAINT);
            closeAllCards();
        });
        binding.btnShapeLine.setOnClickListener(v -> {
            binding.drawCanvas.setTool(ToolType.SHAPE);
            binding.drawCanvas.shapeTool.setShapeType(com.animate.engine.tools.ShapeTool.Type.LINE);
            updateToolSelectionUI(ToolType.SHAPE);
            closeAllCards();
        });
        binding.btnShapeRect.setOnClickListener(v -> {
            binding.drawCanvas.setTool(ToolType.SHAPE);
            binding.drawCanvas.shapeTool.setShapeType(com.animate.engine.tools.ShapeTool.Type.RECTANGLE);
            updateToolSelectionUI(ToolType.SHAPE);
            closeAllCards();
        });
        binding.btnShapeCircle.setOnClickListener(v -> {
            binding.drawCanvas.setTool(ToolType.SHAPE);
            binding.drawCanvas.shapeTool.setShapeType(com.animate.engine.tools.ShapeTool.Type.CIRCLE);
            updateToolSelectionUI(ToolType.SHAPE);
            closeAllCards();
        });
        binding.btnShapeTriangle.setOnClickListener(v -> {
            binding.drawCanvas.setTool(ToolType.SHAPE);
            binding.drawCanvas.shapeTool.setShapeType(com.animate.engine.tools.ShapeTool.Type.TRIANGLE);
            updateToolSelectionUI(ToolType.SHAPE);
            closeAllCards();
        });
        binding.btnShapeStar.setOnClickListener(v -> {
            binding.drawCanvas.setTool(ToolType.SHAPE);
            binding.drawCanvas.shapeTool.setShapeType(com.animate.engine.tools.ShapeTool.Type.STAR);
            updateToolSelectionUI(ToolType.SHAPE);
            closeAllCards();
        });

        binding.btnMaterials.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            activityResultLauncherMaterials.launch(intent);
        });
    }

    private void showGridDialog(DrawCanvas canvas) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(canvas.getContext(), android.app.AlertDialog.THEME_DEVICE_DEFAULT_DARK);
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
        android.app.AlertDialog dialog = builder.create();
        dialog.show();
        styleDialog(dialog);
    }

    private void styleDialog(android.app.AlertDialog dialog) {
        if (dialog != null && dialog.getWindow() != null) {
            android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
            gd.setColor(Color.parseColor("#E6121212"));
            gd.setCornerRadius(48);
            dialog.getWindow().setBackgroundDrawable(gd);

            android.view.WindowManager.LayoutParams lp = dialog.getWindow().getAttributes();
            lp.width = (int) (dialog.getContext().getResources().getDisplayMetrics().widthPixels * 0.85);
            dialog.getWindow().setAttributes(lp);
        }
    }

    private class MainActivityLayersAdapter extends RecyclerView.Adapter<MainActivityLayersAdapter.ViewHolder> {
        private final List<DrawingLayer> layersList;

        public MainActivityLayersAdapter(List<DrawingLayer> list) {
            this.layersList = list;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_layer, parent, false);
            return new ViewHolder(v);
        }

        @SuppressLint("SetTextI18n")
        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            int idx = layersList.size() - 1 - position;
            DrawingLayer layer = layersList.get(idx);

            holder.tvLayerName.setText(layer.getName());
            
            boolean isActive = (layer == binding.drawCanvas.getActiveLayer());
            holder.viewActiveIndicator.setVisibility(isActive ? View.VISIBLE : View.INVISIBLE);
            holder.itemView.setSelected(isActive);

            int opacityPct = (int) (layer.getOpacity() * 100);
            holder.tvLayerInfo.setText(opacityPct + "%  Normal");

            holder.btnVisibility.setImageResource(layer.isVisible() ? R.drawable.ic_visibility_small : R.drawable.ic_visibility_off);
            holder.btnLock.setImageResource(layer.isLocked() ? R.drawable.ic_lock_small : R.drawable.ic_lock_small);

            holder.btnVisibility.setOnClickListener(v -> {
                layer.setVisible(!layer.isVisible());
                notifyItemChanged(position);
                binding.drawCanvas.invalidate();
            });

            holder.btnLock.setOnClickListener(v -> {
                layer.setLocked(!layer.isLocked());
                notifyItemChanged(position);
            });

            holder.btnMoveUp.setOnClickListener(v -> {
                if (idx < layersList.size() - 1) {
                    Collections.swap(layersList, idx, idx + 1);
                    binding.drawCanvas.historyManager.reRender(layersList);
                    updateLayersUI();
                    binding.drawCanvas.invalidate();
                }
            });

            holder.btnMoveDown.setOnClickListener(v -> {
                if (idx > 0) {
                    Collections.swap(layersList, idx, idx - 1);
                    binding.drawCanvas.historyManager.reRender(layersList);
                    updateLayersUI();
                    binding.drawCanvas.invalidate();
                }
            });

            holder.btnDelete.setOnClickListener(v -> {
                if (layersList.size() <= 1) {
                    Toast.makeText(MainActivity.this, "Cannot delete the only layer", Toast.LENGTH_SHORT).show();
                    return;
                }
                new MaterialAlertDialogBuilder(MainActivity.this)
                        .setTitle("Delete Layer")
                        .setMessage("Are you sure you want to delete \"" + layer.getName() + "\"?")
                        .setPositiveButton("Delete", (dialog, which) -> {
                            binding.drawCanvas.deleteLayer(layer);
                            updateLayersUI();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            });

            holder.tvLayerName.setOnClickListener(v -> {
                EditText input = new EditText(MainActivity.this);
                input.setText(layer.getName());
                input.setSelection(layer.getName().length());
                
                new MaterialAlertDialogBuilder(MainActivity.this)
                        .setTitle("Rename Layer")
                        .setView(input)
                        .setPositiveButton("Rename", (dialog, which) -> {
                            String name = input.getText().toString().trim();
                            if (!name.isEmpty()) {
                                layer.setName(name);
                                notifyItemChanged(position);
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            });

            holder.itemView.setOnClickListener(v -> {
                binding.drawCanvas.setActiveLayer(layer);
                updateLayersUI();
            });
        }

        @Override
        public int getItemCount() {
            return layersList.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            View viewActiveIndicator;
            TextView tvLayerName;
            TextView tvLayerInfo;
            ImageButton btnVisibility;
            ImageButton btnLock;
            ImageButton btnMoveUp;
            ImageButton btnMoveDown;
            ImageButton btnDelete;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                viewActiveIndicator = itemView.findViewById(R.id.viewActiveIndicator);
                tvLayerName = itemView.findViewById(R.id.tvLayerName);
                tvLayerInfo = itemView.findViewById(R.id.tvLayerInfo);
                btnVisibility = itemView.findViewById(R.id.btnVisibility);
                btnLock = itemView.findViewById(R.id.btnLock);
                btnMoveUp = itemView.findViewById(R.id.btnMoveUp);
                btnMoveDown = itemView.findViewById(R.id.btnMoveDown);
                btnDelete = itemView.findViewById(R.id.btnDelete);
            }
        }
    }

    private int getThemeColor(int attrResId) {
        android.util.TypedValue typedValue = new android.util.TypedValue();
        getTheme().resolveAttribute(attrResId, typedValue, true);
        return typedValue.data;
    }

    private void saveProject() {
        if (currentProject != null) {
            currentProject.setWidth(binding.drawCanvas.documentSize.x);
            currentProject.setHeight(binding.drawCanvas.documentSize.y);

            String svgContent = binding.drawCanvas.getSVGString();
            ProjectManager.saveProjectSVG(this, currentProject.getId(), svgContent);

            Bitmap thumbnail = binding.drawCanvas.toBitmap();
            ProjectManager.saveProjectThumbnail(this, currentProject.getId(), thumbnail);

            currentProject.setLastModified(System.currentTimeMillis());
            ProjectManager.saveProjectMetadata(this, currentProject);

            // Save brush and eraser configurations (per-project key)
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
            String prefix = currentProject.getId();
            binding.drawCanvas.paintTool.getActiveBrush().saveToPreferences(prefs, prefix + "_paint_brush");
            binding.drawCanvas.eraserTool.getActiveBrush().saveToPreferences(prefs, prefix + "_eraser_brush");

            // Save project colors
            prefs.edit()
                    .putInt(prefix + "_strokeColor", prefs.getInt("strokeColor", Color.BLACK))
                    .putInt(prefix + "_fillColor", prefs.getInt("fillColor", 0x10000000))
                    .putInt(prefix + "_documentColor", binding.drawCanvas.documentColor)
                    .apply();
        }
    }

    private void saveAndExit() {
        saveProject();
        finish();
    }

    private void triggerExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/png");
        intent.putExtra(Intent.EXTRA_TITLE, (currentProject != null ? currentProject.getName() : "exported") + ".png");
        intent = Intent.createChooser(intent, "Export image");
        activityResultLauncherExport.launch(intent);
    }

    @Override
    protected void onPause() {
        saveProject();
        super.onPause();
    }

    @SuppressLint("MissingSuperCall")
    @Override
    public void onBackPressed() {
        saveAndExit();
    }
}

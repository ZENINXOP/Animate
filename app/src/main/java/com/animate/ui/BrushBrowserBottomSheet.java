package com.animate.ui;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.animate.R;
import com.animate.engine.BrushManager;
import com.animate.engine.BrushPreviewGenerator;
import com.animate.engine.tools.PaintTool;
import com.animate.model.BrushCategory;
import com.animate.model.BrushInfo;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class BrushBrowserBottomSheet extends BottomSheetDialogFragment {
    public static final String TAG = "BrushBrowserBottomSheet";

    private BrushManager brushManager;
    private BrushPreviewGenerator previewGenerator;
    private BrushBrowserAdapter adapter;
    private SidebarCategoryAdapter sidebarAdapter;
    
    private RecyclerView rvBrushes;
    private RecyclerView rvSidebarCategories;
    private ImageView ivLargeBrushPreview;
    private TextView tvLargeBrushName;
    
    private SeekBar sbThickness, sbOpacity;
    private TextView tvThicknessVal, tvOpacityVal;
    private ImageButton btnThicknessMinus, btnThicknessPlus;
    private ImageButton btnOpacityMinus, btnOpacityPlus;

    private BrushInfo selectedBrush;
    private com.google.android.material.button.MaterialButtonToggleGroup toggleGroupTabs;
    private EditText etSearch;
    private PaintTool paintTool;
    private BrushCategory currentCategory = BrushCategory.ALL;
    private boolean isProgrammaticScroll = false;

    private OnBrushSelectedListener listener;

    public interface OnBrushSelectedListener {
        void onBrushSelected(BrushInfo brush);
    }

    public void setOnBrushSelectedListener(OnBrushSelectedListener listener) {
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_brush_browser, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        rvBrushes = view.findViewById(R.id.rvBrushes);
        rvSidebarCategories = view.findViewById(R.id.rvSidebarCategories);
        ivLargeBrushPreview = view.findViewById(R.id.ivLargeBrushPreview);
        tvLargeBrushName = view.findViewById(R.id.tvLargeBrushName);
        
        sbThickness = view.findViewById(R.id.sbThickness);
        sbOpacity = view.findViewById(R.id.sbOpacity);
        tvThicknessVal = view.findViewById(R.id.tvThicknessVal);
        tvOpacityVal = view.findViewById(R.id.tvOpacityVal);
        btnThicknessMinus = view.findViewById(R.id.btnThicknessMinus);
        btnThicknessPlus = view.findViewById(R.id.btnThicknessPlus);
        btnOpacityMinus = view.findViewById(R.id.btnOpacityMinus);
        btnOpacityPlus = view.findViewById(R.id.btnOpacityPlus);

        ImageButton btnClose = view.findViewById(R.id.btnClose);
        ImageButton btnAddBrush = view.findViewById(R.id.btnAddBrush);
        etSearch = view.findViewById(R.id.etSearch);

        btnClose.setOnClickListener(v -> dismiss());
        btnAddBrush.setOnClickListener(v -> {
            BrushInfo blankBrush = new BrushInfo("dl_custom_" + System.currentTimeMillis(), "Custom Brush", BrushCategory.PEN);
            BrushCustomizerBottomSheet customizer = BrushCustomizerBottomSheet.newInstance(blankBrush, true, savedBrush -> {
                loadBrushesForCurrentTab(etSearch.getText().toString());
                selectedBrush = savedBrush;
                if (paintTool != null) {
                    paintTool.loadBrushInfo(savedBrush);
                }
                updateLargePreview();
                updateSlidersState();
                scrollToActiveBrush();
            });
            customizer.show(getParentFragmentManager(), BrushCustomizerBottomSheet.TAG);
        });

        // Get the active paint tool from MainActivity
        if (getActivity() instanceof MainActivity) {
            MainActivity activity = (MainActivity) getActivity();
            paintTool = activity.getCanvas().paintTool;
            selectedBrush = paintTool.getActiveBrushInfo();
        }

        setupRecyclerViews();

        // Load BrushManager asynchronously
        android.content.Context appContext = requireContext().getApplicationContext();
        Thread libraryLoader = new Thread(() -> {
            BrushManager loadedManager = BrushManager.getInstance(appContext);
            view.post(() -> {
                if (!isAdded() || getView() != view) {
                    return;
                }
                brushManager = loadedManager;
                previewGenerator = loadedManager.getPreviewGenerator();
                
                setupSidebarCategories();
                setupSearch(etSearch);
                setupSliders();
                setupTabs();
                loadBrushesForCurrentTab("");

                // Set initial state based on active brush
                if (selectedBrush != null) {
                    updateLargePreview();
                    updateSlidersState();
                    scrollToActiveBrush();
                }
            });
        }, "BrushMenuLoader");
        libraryLoader.start();
        
        toggleGroupTabs = view.findViewById(R.id.toggleGroupTabs);
    }

    private void setupRecyclerViews() {
        rvBrushes.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvSidebarCategories.setLayoutManager(new LinearLayoutManager(requireContext()));

        // Add scroll listener to sync brush scrolling with category sidebar highlights
        rvBrushes.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                if (isProgrammaticScroll) return;

                LinearLayoutManager layoutManager = (LinearLayoutManager) recyclerView.getLayoutManager();
                if (layoutManager != null && sidebarAdapter != null && adapter != null) {
                    int firstVisiblePos = layoutManager.findFirstVisibleItemPosition();
                    if (firstVisiblePos != RecyclerView.NO_POSITION && firstVisiblePos < adapter.getItemCount()) {
                        BrushInfo brush = adapter.getBrushes().get(firstVisiblePos);
                        BrushCategory cat = brush.getCategory();
                        if (cat != currentCategory) {
                            currentCategory = cat;
                            sidebarAdapter.setSelectedCategory(currentCategory);
                            // Centering scroll of sidebar
                            rvSidebarCategories.smoothScrollToPosition(currentCategory.ordinal());
                        }
                    }
                }
            }

            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    isProgrammaticScroll = false;
                }
            }
        });
    }

    private void setupSidebarCategories() {
        List<BrushCategory> categories = new ArrayList<>(Arrays.asList(BrushCategory.values()));
        // Filter out ALL and FAVORITES to make scrolling continuous across physical categories
        categories.remove(BrushCategory.ALL);
        categories.remove(BrushCategory.FAVORITES);

        sidebarAdapter = new SidebarCategoryAdapter(categories, currentCategory, category -> {
            currentCategory = category;
            scrollToCategory(category);
        });
        rvSidebarCategories.setAdapter(sidebarAdapter);
    }

    private void scrollToCategory(BrushCategory category) {
        if (adapter == null) return;
        
        int targetPos = -1;
        List<BrushInfo> list = adapter.getBrushes();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getCategory() == category) {
                targetPos = i;
                break;
            }
        }

        if (targetPos != -1) {
            LinearLayoutManager layoutManager = (LinearLayoutManager) rvBrushes.getLayoutManager();
            if (layoutManager != null) {
                isProgrammaticScroll = true;
                layoutManager.scrollToPositionWithOffset(targetPos, 0);
            }
        }
    }

    private void scrollToActiveBrush() {
        if (adapter == null || selectedBrush == null) return;

        int targetPos = -1;
        List<BrushInfo> list = adapter.getBrushes();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId().equals(selectedBrush.getId())) {
                targetPos = i;
                break;
            }
        }

        if (targetPos != -1) {
            LinearLayoutManager layoutManager = (LinearLayoutManager) rvBrushes.getLayoutManager();
            if (layoutManager != null) {
                layoutManager.scrollToPositionWithOffset(targetPos, 0);
            }
        }
    }

    private void setupSearch(EditText etSearch) {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                loadBrushesForCurrentTab(s.toString());
            }
        });
    }

    private void setupSliders() {
        // Thickness (1 to 200)
        sbThickness.setMax(199);
        sbThickness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (selectedBrush != null) {
                    float size = progress + 1.0f;
                    selectedBrush.setSize(size);
                    tvThicknessVal.setText(String.format(Locale.US, "%.1fpx", size));
                    if (fromUser && paintTool != null) {
                        paintTool.loadBrushInfo(selectedBrush);
                        updateLargePreview();
                    }
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnThicknessMinus.setOnClickListener(v -> {
            if (selectedBrush != null) {
                float size = Math.max(1.0f, selectedBrush.getSize() - 1.0f);
                selectedBrush.setSize(size);
                sbThickness.setProgress((int) (size - 1.0f));
                tvThicknessVal.setText(String.format(Locale.US, "%.1fpx", size));
                if (paintTool != null) {
                    paintTool.loadBrushInfo(selectedBrush);
                    updateLargePreview();
                }
            }
        });

        btnThicknessPlus.setOnClickListener(v -> {
            if (selectedBrush != null) {
                float size = Math.min(200.0f, selectedBrush.getSize() + 1.0f);
                selectedBrush.setSize(size);
                sbThickness.setProgress((int) (size - 1.0f));
                tvThicknessVal.setText(String.format(Locale.US, "%.1fpx", size));
                if (paintTool != null) {
                    paintTool.loadBrushInfo(selectedBrush);
                    updateLargePreview();
                }
            }
        });

        // Opacity (0 to 100)
        sbOpacity.setMax(100);
        sbOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (selectedBrush != null) {
                    float opacity = progress / 100.0f;
                    selectedBrush.setOpacity(opacity);
                    tvOpacityVal.setText(String.format(Locale.US, "%d%%", progress));
                    if (fromUser && paintTool != null) {
                        paintTool.loadBrushInfo(selectedBrush);
                        updateLargePreview();
                    }
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnOpacityMinus.setOnClickListener(v -> {
            if (selectedBrush != null) {
                float opacity = Math.max(0.0f, selectedBrush.getOpacity() - 0.05f);
                selectedBrush.setOpacity(opacity);
                sbOpacity.setProgress((int) (opacity * 100));
                tvOpacityVal.setText(String.format(Locale.US, "%d%%", (int) (opacity * 100)));
                if (paintTool != null) {
                    paintTool.loadBrushInfo(selectedBrush);
                    updateLargePreview();
                }
            }
        });

        btnOpacityPlus.setOnClickListener(v -> {
            if (selectedBrush != null) {
                float opacity = Math.min(1.0f, selectedBrush.getOpacity() + 0.05f);
                selectedBrush.setOpacity(opacity);
                sbOpacity.setProgress((int) (opacity * 100));
                tvOpacityVal.setText(String.format(Locale.US, "%d%%", (int) (opacity * 100)));
                if (paintTool != null) {
                    paintTool.loadBrushInfo(selectedBrush);
                    updateLargePreview();
                }
            }
        });
    }

    private void updateSlidersState() {
        if (selectedBrush != null) {
            sbThickness.setProgress((int) (selectedBrush.getSize() - 1.0f));
            tvThicknessVal.setText(String.format(Locale.US, "%.1fpx", selectedBrush.getSize()));

            sbOpacity.setProgress((int) (selectedBrush.getOpacity() * 100));
            tvOpacityVal.setText(String.format(Locale.US, "%d%%", (int) (selectedBrush.getOpacity() * 100)));
        }
    }

    private int getCurrentTabId() {
        if (toggleGroupTabs != null) {
            return toggleGroupTabs.getCheckedButtonId();
        }
        return R.id.btnTabBasic;
    }

    private void loadBrushesForCurrentTab(String searchQuery) {
        if (brushManager == null) return;
        int tabId = getCurrentTabId();
        List<BrushInfo> sourceList;
        
        if (tabId == R.id.btnTabFavorites) {
            sourceList = brushManager.getFavorites();
        } else if (tabId == R.id.btnTabCustom) {
            List<BrushInfo> all = brushManager.getAllBrushes();
            sourceList = new ArrayList<>();
            for (BrushInfo b : all) {
                if (b.getId().startsWith("dl_custom_")) {
                    sourceList.add(b);
                }
            }
        } else {
            // Basic tab: built-in only
            List<BrushInfo> all = brushManager.getAllBrushes();
            sourceList = new ArrayList<>();
            for (BrushInfo b : all) {
                if (!b.getId().startsWith("dl_custom_")) {
                    sourceList.add(b);
                }
            }
        }

        // Filter out erasers
        List<BrushInfo> filtered = new ArrayList<>();
        for (BrushInfo b : sourceList) {
            if (!b.isEraser()) {
                filtered.add(b);
            }
        }

        // Apply search query if present
        if (searchQuery != null && !searchQuery.trim().isEmpty()) {
            String lowerQuery = searchQuery.trim().toLowerCase();
            List<BrushInfo> searchResults = new ArrayList<>();
            for (BrushInfo b : filtered) {
                if (b.getName().toLowerCase().contains(lowerQuery) ||
                    b.getCategory().getDisplayName().toLowerCase().contains(lowerQuery)) {
                    searchResults.add(b);
                }
            }
            filtered = searchResults;
        }

        // Sort by category order for consistency
        Collections.sort(filtered, (b1, b2) -> {
            int ord1 = b1.getCategory().ordinal();
            int ord2 = b2.getCategory().ordinal();
            return Integer.compare(ord1, ord2);
        });

        setAdapterData(filtered);
        if (selectedBrush != null && adapter != null) {
            adapter.setSelectedBrushId(selectedBrush.getId());
        }
    }

    private void setupTabs() {
        if (toggleGroupTabs != null) {
            // Set initial selection styling
            updateTabUI(R.id.btnTabBasic);

            toggleGroupTabs.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
                if (isChecked) {
                    updateTabUI(checkedId);
                    String query = etSearch != null ? etSearch.getText().toString() : "";
                    loadBrushesForCurrentTab(query);
                }
            });
        }
    }

    private void updateTabUI(int checkedId) {
        View view = getView();
        if (view == null) return;

        Button btnBasic = view.findViewById(R.id.btnTabBasic);
        Button btnCustom = view.findViewById(R.id.btnTabCustom);
        Button btnFavorites = view.findViewById(R.id.btnTabFavorites);
        ImageButton btnAddBrush = view.findViewById(R.id.btnAddBrush);

        if (btnBasic == null || btnCustom == null || btnFavorites == null) return;

        int darkGrey = android.graphics.Color.parseColor("#888888");
        int white = android.graphics.Color.WHITE;
        int activeBlueBg = android.graphics.Color.parseColor("#2A3F5F");
        int trans = android.graphics.Color.TRANSPARENT;

        // Apply background and text colors
        btnBasic.setBackgroundColor(checkedId == R.id.btnTabBasic ? activeBlueBg : trans);
        btnBasic.setTextColor(checkedId == R.id.btnTabBasic ? white : darkGrey);

        btnCustom.setBackgroundColor(checkedId == R.id.btnTabCustom ? activeBlueBg : trans);
        btnCustom.setTextColor(checkedId == R.id.btnTabCustom ? white : darkGrey);

        btnFavorites.setBackgroundColor(checkedId == R.id.btnTabFavorites ? activeBlueBg : trans);
        btnFavorites.setTextColor(checkedId == R.id.btnTabFavorites ? white : darkGrey);

        // Make add new brush option visible only when Custom brushes tab is selected
        if (btnAddBrush != null) {
            btnAddBrush.setVisibility(checkedId == R.id.btnTabCustom ? View.VISIBLE : View.GONE);
        }
    }

    private void setAdapterData(List<BrushInfo> brushes) {
        adapter = new BrushBrowserAdapter(brushes, previewGenerator,
            (brush) -> {
                selectedBrush = brush;
                adapter.setSelectedBrushId(brush.getId());
                updateLargePreview();
                updateSlidersState();
                if (paintTool != null) {
                    paintTool.loadBrushInfo(brush);
                }
                if (listener != null) {
                    listener.onBrushSelected(brush);
                }
                // Do not dismiss bottom sheet anymore, user will close manually
            },
            brush -> {
                brushManager.toggleFavorite(brush);
                String query = etSearch != null ? etSearch.getText().toString() : "";
                loadBrushesForCurrentTab(query);
            },
            brush -> {
                // Open customizer sheet for this brush
                BrushCustomizerBottomSheet customizer = BrushCustomizerBottomSheet.newInstance(brush, false, savedBrush -> {
                    String query = etSearch != null ? etSearch.getText().toString() : "";
                    loadBrushesForCurrentTab(query);
                    selectedBrush = savedBrush;
                    if (paintTool != null) {
                        paintTool.loadBrushInfo(savedBrush);
                    }
                    updateLargePreview();
                    updateSlidersState();
                    scrollToActiveBrush();
                });
                customizer.show(getParentFragmentManager(), BrushCustomizerBottomSheet.TAG);
            }
        );
        rvBrushes.setAdapter(adapter);
    }

    private void updateLargePreview() {
        if (selectedBrush == null || previewGenerator == null) return;

        tvLargeBrushName.setText(selectedBrush.humanizeName() + " - " + selectedBrush.getCategory().getDisplayName());

        int widthPx = 500;
        int heightPx = 100;
        previewGenerator.generatePreviewAsync(selectedBrush, widthPx, heightPx, (brushInfo, preview) -> {
            if (selectedBrush == brushInfo && preview != null && !preview.isRecycled()) {
                ivLargeBrushPreview.post(() -> ivLargeBrushPreview.setImageBitmap(preview));
            }
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog != null) {
            View bottomSheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                // Force parent container height to exactly 520dp so it stays strictly half-screen
                ViewGroup.LayoutParams layoutParams = bottomSheet.getLayoutParams();
                if (layoutParams != null) {
                    int peekHeightPx = (int) (520 * getResources().getDisplayMetrics().density);
                    layoutParams.height = peekHeightPx;
                    bottomSheet.setLayoutParams(layoutParams);
                }

                BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(bottomSheet);
                int peekHeightPx = (int) (520 * getResources().getDisplayMetrics().density);
                behavior.setPeekHeight(peekHeightPx);
                behavior.setFitToContents(true); // Fit to the 520dp content height
                behavior.setSkipCollapsed(true);  // Skip collapsed state to open directly to the fixed height
                behavior.setHideable(true);
                behavior.setDraggable(false);    // Disable drag gestures on sheet to allow smooth child recyclerview scrolling
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED); // Open directly to the 520dp expanded state
            }
        }
    }
}

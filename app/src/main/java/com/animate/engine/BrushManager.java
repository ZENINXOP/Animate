package com.animate.engine;

import android.content.Context;
import android.content.SharedPreferences;

import com.animate.model.BrushCategory;
import com.animate.model.BrushInfo;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class BrushManager {
    private static BrushManager instance;
    private final BrushRepository repository;
    private final BrushPreviewGenerator previewGenerator;
    private final SharedPreferences prefs;
    private BrushInfo selectedBrush;
    private final Set<String> favoriteIds = new LinkedHashSet<>();
    private final List<String> recentIds = new ArrayList<>();

    private BrushManager(Context context) {
        repository = new BrushRepository(context);
        repository.initialize();
        previewGenerator = new BrushPreviewGenerator(context);
        prefs = context.getSharedPreferences("brush_prefs", Context.MODE_PRIVATE);
        loadFavorites();
        loadRecent();
    }

    public static synchronized BrushManager getInstance(Context context) {
        if (instance == null) {
            instance = new BrushManager(context);
        }
        return instance;
    }

    public boolean saveCustomBrush(BrushInfo brush) {
        return repository.saveCustomBrush(brush);
    }

    public List<BrushInfo> getAllBrushes() {
        return repository.getAllBrushes();
    }

    public List<BrushInfo> getBrushesByCategory(BrushCategory category) {
        return repository.getBrushesByCategory(category);
    }

    public List<BrushInfo> searchBrushes(String query) {
        return repository.search(query);
    }

    public void selectBrush(BrushInfo brush) {
        selectedBrush = brush;
        recordUsage(brush);
    }

    public BrushInfo getSelectedBrush() {
        return selectedBrush;
    }

    public void toggleFavorite(BrushInfo brush) {
        String id = brush.getId();
        if (favoriteIds.contains(id)) {
            favoriteIds.remove(id);
            brush.setFavorite(false);
        } else {
            favoriteIds.add(id);
            brush.setFavorite(true);
        }
        saveFavorites();
    }

    public boolean isFavorite(BrushInfo brush) {
        return favoriteIds.contains(brush.getId());
    }

    public List<BrushInfo> getFavorites() {
        List<BrushInfo> all = repository.getAllBrushes();
        List<BrushInfo> favs = new ArrayList<>();
        for (BrushInfo b : all) {
            if (favoriteIds.contains(b.getId())) {
                b.setFavorite(true);
                favs.add(b);
            }
        }
        return favs;
    }

    public List<BrushInfo> getRecentlyUsed() {
        List<BrushInfo> all = repository.getAllBrushes();
        List<BrushInfo> recent = new ArrayList<>();
        for (String id : recentIds) {
            for (BrushInfo b : all) {
                if (b.getId().equals(id)) {
                    recent.add(b);
                    break;
                }
            }
        }
        return recent;
    }

    public void recordUsage(BrushInfo brush) {
        String id = brush.getId();
        recentIds.remove(id);
        recentIds.add(0, id);
        while (recentIds.size() > 20) {
            recentIds.remove(recentIds.size() - 1);
        }
        saveRecent();
    }

    public BrushPreviewGenerator getPreviewGenerator() {
        return previewGenerator;
    }

    private void loadFavorites() {
        favoriteIds.clear();
        Set<String> saved = prefs.getStringSet("favorites", new LinkedHashSet<>());
        favoriteIds.addAll(saved);
        for (BrushInfo b : repository.getAllBrushes()) {
            b.setFavorite(favoriteIds.contains(b.getId()));
        }
    }

    private void saveFavorites() {
        prefs.edit().putStringSet("favorites", favoriteIds).apply();
    }

    private void loadRecent() {
        recentIds.clear();
        String saved = prefs.getString("recent", "");
        if (!saved.isEmpty()) {
            String[] ids = saved.split(",");
            for (String id : ids) {
                if (!id.isEmpty()) recentIds.add(id);
            }
        }
    }

    private void saveRecent() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < recentIds.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(recentIds.get(i));
        }
        prefs.edit().putString("recent", sb.toString()).apply();
    }
}

package com.animate.engine;

import android.content.Context;

import com.animate.model.BrushCategory;
import com.animate.model.BrushInfo;

import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class BrushRepository {
    private final Context context;
    private final List<BrushInfo> allBrushes = new ArrayList<>();

    public BrushRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    public void initialize() {
        allBrushes.clear();
        loadBuiltInBrushes();
        loadDownloadedBrushes();
    }

    private void loadBuiltInBrushes() {
        try {
            String[] brushFiles = context.getAssets().list("brushes");
            if (brushFiles == null) return;

            for (String filename : brushFiles) {
                if (!filename.endsWith(".json")) continue;
                try {
                    String json = readAsset("brushes/" + filename);
                    JSONObject obj = new JSONObject(json);
                    String id = "builtin_" + filename.replace(".json", "");
                    BrushInfo info = BrushInfo.fromJson(id, obj);
                    allBrushes.add(info);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void loadDownloadedBrushes() {
        File brushesDir = new File(context.getFilesDir(), "brushes");
        if (!brushesDir.exists()) return;

        File[] packs = brushesDir.listFiles();
        if (packs == null) return;

        for (File pack : packs) {
            if (!pack.isDirectory()) continue;
            File[] brushFiles = pack.listFiles((dir, name) -> name.endsWith(".json"));
            if (brushFiles == null) continue;

            for (File brushFile : brushFiles) {
                try {
                    String json = readFile(brushFile);
                    JSONObject obj = new JSONObject(json);
                    String id = "dl_" + pack.getName() + "_" + brushFile.getName().replace(".json", "");
                    BrushInfo info = BrushInfo.fromJson(id, obj);
                    allBrushes.add(info);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }

    public boolean saveCustomBrush(BrushInfo brush) {
        try {
            File customDir = new File(context.getFilesDir(), "brushes/custom");
            if (!customDir.exists()) {
                customDir.mkdirs();
            }
            // Ensure ID is formatted for the custom folder loading
            String cleanId = brush.getId();
            if (!cleanId.startsWith("dl_custom_")) {
                cleanId = "dl_custom_" + cleanId;
            }
            String filename = cleanId.replace("dl_custom_", "") + ".json";
            File brushFile = new File(customDir, filename);
            
            JSONObject obj = brush.toJson();
            String json = obj.toString();
            
            try (java.io.FileOutputStream fos = new java.io.FileOutputStream(brushFile)) {
                fos.write(json.getBytes(StandardCharsets.UTF_8));
            }
            
            int existingIdx = -1;
            for (int i = 0; i < allBrushes.size(); i++) {
                if (allBrushes.get(i).getId().equals(brush.getId())) {
                    existingIdx = i;
                    break;
                }
            }
            if (existingIdx != -1) {
                allBrushes.set(existingIdx, brush);
            } else {
                allBrushes.add(brush);
            }
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public List<BrushInfo> getAllBrushes() {
        return new ArrayList<>(allBrushes);
    }

    public List<BrushInfo> getBrushesByCategory(BrushCategory category) {
        if (category == BrushCategory.ALL) return getAllBrushes();
        if (category == BrushCategory.FAVORITES) {
            List<BrushInfo> favs = new ArrayList<>();
            for (BrushInfo b : allBrushes) {
                if (b.isFavorite()) favs.add(b);
            }
            return favs;
        }
        List<BrushInfo> filtered = new ArrayList<>();
        for (BrushInfo b : allBrushes) {
            if (b.getCategory() == category) filtered.add(b);
        }
        return filtered;
    }

    public List<BrushInfo> search(String query) {
        List<BrushInfo> results = new ArrayList<>();
        String lower = query.toLowerCase();
        for (BrushInfo b : allBrushes) {
            if (b.getName().toLowerCase().contains(lower) ||
                b.getCategory().getDisplayName().toLowerCase().contains(lower)) {
                results.add(b);
            }
        }
        return results;
    }

    private String readAsset(String path) throws IOException {
        try (InputStream is = context.getAssets().open(path)) {
            byte[] buf = new byte[is.available()];
            is.read(buf);
            return new String(buf, StandardCharsets.UTF_8);
        }
    }

    private String readFile(File file) throws IOException {
        byte[] buf = new byte[(int) file.length()];
        try (java.io.FileInputStream fis = new java.io.FileInputStream(file)) {
            fis.read(buf);
        }
        return new String(buf, StandardCharsets.UTF_8);
    }
}

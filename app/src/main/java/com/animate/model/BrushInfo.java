package com.animate.model;

import org.json.JSONException;
import org.json.JSONObject;

public class BrushInfo {
    private final String id;
    private String name;
    private BrushCategory category;
    private float size;
    private float opacity;
    private float flow;
    private float hardness;
    private float spacing;
    private float scatter;
    private float rotation;
    private float angle;
    private float randomSize;
    private float randomOpacity;
    private float wetness;
    private boolean eraser;
    private boolean favorite;
    private String texture;
    private float textureOpacity;
    private float textureScale;
    private String stamp;
    private boolean followRotation;

    public BrushInfo(String id, String name, BrushCategory category) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.size = 25f;
        this.opacity = 1f;
        this.flow = 1f;
        this.hardness = 0.9f;
        this.spacing = 0.05f;
        this.textureOpacity = 0.0f;
        this.textureScale = 1.0f;
    }

    public static BrushInfo fromJson(String id, JSONObject json) throws JSONException {
        BrushCategory cat = BrushCategory.ALL;
        String catStr = json.optString("category", "");
        if (!catStr.isEmpty()) {
            try {
                cat = BrushCategory.valueOf(catStr.toUpperCase());
            } catch (IllegalArgumentException e) {
                // Map old categories to new ones
                switch (catStr.toLowerCase()) {
                    case "ink": cat = BrushCategory.PEN; break;
                    case "marker": case "paint": case "oil":
                        cat = BrushCategory.BRUSH; break;
                    case "nature": case "cloud": case "comic":
                        cat = BrushCategory.SPECIAL; break;
                    case "anime": cat = BrushCategory.DIGITAL; break;
                    case "blend": cat = BrushCategory.BRUSH; break;
                    case "pattern": cat = BrushCategory.STAMP; break;
                    case "effects": cat = BrushCategory.LIGHT; break;
                    default: cat = BrushCategory.BRUSH; break;
                }
            }
        }

        BrushInfo info = new BrushInfo(id, json.getString("name"), cat);
        info.size = (float) json.optDouble("size", 25.0);
        info.opacity = (float) json.optDouble("opacity", 1.0);
        info.flow = (float) json.optDouble("flow", 1.0);
        info.hardness = (float) json.optDouble("hardness", 0.9);
        info.spacing = (float) json.optDouble("spacing", 0.05);
        info.scatter = (float) json.optDouble("scatter", 0.0);
        info.rotation = (float) json.optDouble("rotation", 0.0);
        info.angle = (float) json.optDouble("angle", 0.0);
        info.randomSize = (float) json.optDouble("randomSize", 0.0);
        info.randomOpacity = (float) json.optDouble("randomOpacity", 0.0);
        info.wetness = (float) json.optDouble("wetness", 0.0);
        info.eraser = json.optBoolean("eraser", false);
        info.texture = json.optString("texture", null);
        info.textureOpacity = (float) json.optDouble("textureOpacity", 0.0);
        info.textureScale = (float) json.optDouble("textureScale", 1.0);
        info.stamp = json.optString("stamp", null);
        info.followRotation = json.optBoolean("followRotation", false);
        return info;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject json = new JSONObject();
        json.put("name", name);
        json.put("category", category.name());
        json.put("size", size);
        json.put("opacity", opacity);
        json.put("flow", flow);
        json.put("hardness", hardness);
        json.put("spacing", spacing);
        json.put("scatter", scatter);
        json.put("rotation", rotation);
        json.put("angle", angle);
        json.put("randomSize", randomSize);
        json.put("randomOpacity", randomOpacity);
        json.put("wetness", wetness);
        json.put("eraser", eraser);
        if (texture != null) {
            json.put("texture", texture);
            json.put("textureOpacity", textureOpacity);
            json.put("textureScale", textureScale);
        }
        if (stamp != null) {
            json.put("stamp", stamp);
            json.put("followRotation", followRotation);
        }
        return json;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BrushCategory getCategory() { return category; }
    public void setCategory(BrushCategory category) { this.category = category; }
    public float getSize() { return size; }
    public void setSize(float size) { this.size = size; }
    public float getOpacity() { return opacity; }
    public void setOpacity(float opacity) { this.opacity = opacity; }
    public float getFlow() { return flow; }
    public void setFlow(float flow) { this.flow = flow; }
    public float getHardness() { return hardness; }
    public void setHardness(float hardness) { this.hardness = hardness; }
    public float getSpacing() { return spacing; }
    public void setSpacing(float spacing) { this.spacing = spacing; }
    public float getScatter() { return scatter; }
    public void setScatter(float scatter) { this.scatter = scatter; }
    public float getRotation() { return rotation; }
    public void setRotation(float rotation) { this.rotation = rotation; }
    public float getAngle() { return angle; }
    public void setAngle(float angle) { this.angle = angle; }
    public float getRandomSize() { return randomSize; }
    public void setRandomSize(float randomSize) { this.randomSize = randomSize; }
    public float getRandomOpacity() { return randomOpacity; }
    public void setRandomOpacity(float randomOpacity) { this.randomOpacity = randomOpacity; }
    public float getWetness() { return wetness; }
    public void setWetness(float wetness) { this.wetness = wetness; }
    public boolean isEraser() { return eraser; }
    public void setEraser(boolean eraser) { this.eraser = eraser; }
    public boolean isFavorite() { return favorite; }
    public void setFavorite(boolean favorite) { this.favorite = favorite; }
    public String getTexture() { return texture; }
    public void setTexture(String texture) { this.texture = texture; }
    public float getTextureOpacity() { return textureOpacity; }
    public void setTextureOpacity(float textureOpacity) { this.textureOpacity = textureOpacity; }
    public float getTextureScale() { return textureScale; }
    public void setTextureScale(float textureScale) { this.textureScale = textureScale; }
    public String getStamp() { return stamp; }
    public void setStamp(String stamp) { this.stamp = stamp; }
    public boolean isFollowRotation() { return followRotation; }
    public void setFollowRotation(boolean followRotation) { this.followRotation = followRotation; }

    public boolean isStampBrush() {
        return stamp != null && !stamp.isEmpty();
    }

    public String humanizeName() {
        String[] words = name.replace("_", " ").replace("-", " ").split(" ");
        StringBuilder sb = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) continue;
            sb.append(Character.toUpperCase(word.charAt(0)));
            sb.append(word.substring(1).toLowerCase());
            sb.append(' ');
        }
        return sb.toString().trim();
    }
}

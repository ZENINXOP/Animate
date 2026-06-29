package com.animate.model;

import android.graphics.Bitmap;
import android.graphics.Canvas;

public class DrawingLayer {
    private final String id;
    private String name;
    private float opacity = 1.0f;
    private boolean isVisible = true;
    private boolean isLocked = false;
    private Bitmap bitmap;
    private Canvas canvas;

    // Advanced properties
    private boolean isGroup = false;
    private final java.util.List<DrawingLayer> subLayers = new java.util.ArrayList<>();
    private boolean alphaLocked = false;
    private boolean clippingMask = false;
    private boolean referenceLayer = false;
    private int colorTag = android.graphics.Color.TRANSPARENT;

    public DrawingLayer(String id, String name, int width, int height) {
        this.id = id;
        this.name = name;
        this.bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        this.canvas = new Canvas(this.bitmap);
    }

    public String getId() { return id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public float getOpacity() { return opacity; }
    public void setOpacity(float opacity) { this.opacity = opacity; }

    public boolean isVisible() { return isVisible; }
    public void setVisible(boolean visible) { isVisible = visible; }

    public boolean isLocked() { return isLocked; }
    public void setLocked(boolean locked) { isLocked = locked; }

    public Bitmap getBitmap() { return bitmap; }
    public Canvas getCanvas() { return canvas; }

    public boolean isGroup() { return isGroup; }
    public void setGroup(boolean group) { isGroup = group; }

    public java.util.List<DrawingLayer> getSubLayers() { return subLayers; }

    public boolean isAlphaLocked() { return alphaLocked; }
    public void setAlphaLocked(boolean alphaLocked) { this.alphaLocked = alphaLocked; }

    public boolean isClippingMask() { return clippingMask; }
    public void setClippingMask(boolean clippingMask) { this.clippingMask = clippingMask; }

    public boolean isReferenceLayer() { return referenceLayer; }
    public void setReferenceLayer(boolean referenceLayer) { this.referenceLayer = referenceLayer; }

    public int getColorTag() { return colorTag; }
    public void setColorTag(int colorTag) { this.colorTag = colorTag; }

    public void clear() {
        if (bitmap != null) {
            bitmap.eraseColor(android.graphics.Color.TRANSPARENT);
        }
    }

    public DrawingLayer duplicate(String newId, String newName) {
        int w = bitmap != null ? bitmap.getWidth() : 1000;
        int h = bitmap != null ? bitmap.getHeight() : 1000;
        DrawingLayer copy = new DrawingLayer(newId, newName, w, h);
        copy.setOpacity(this.opacity);
        copy.setVisible(this.isVisible);
        copy.setLocked(this.isLocked);
        copy.setGroup(this.isGroup);
        copy.setAlphaLocked(this.alphaLocked);
        copy.setClippingMask(this.clippingMask);
        copy.setReferenceLayer(this.referenceLayer);
        copy.setColorTag(this.colorTag);
        if (this.bitmap != null && !this.isGroup) {
            Canvas copyCanvas = copy.getCanvas();
            copyCanvas.drawBitmap(this.bitmap, 0, 0, null);
        }
        for (DrawingLayer child : this.subLayers) {
            copy.getSubLayers().add(child.duplicate(java.util.UUID.randomUUID().toString(), child.getName() + " Copy"));
        }
        return copy;
    }

    public void recycle() {
        if (bitmap != null) {
            bitmap.recycle();
            bitmap = null;
            canvas = null;
        }
        for (DrawingLayer child : subLayers) {
            child.recycle();
        }
        subLayers.clear();
    }
}

package com.animate.model;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;

import java.util.ArrayList;
import java.util.List;

import com.animate.engine.NativeBrushEngine;

public class StrokeCommand implements DrawingCommand {
    private final String layerId;
    private final Brush brush;
    private final int color;
    private final List<Point> points;
    private final String brushJson;

    public StrokeCommand(String layerId, Brush brush, int color, List<Point> points) {
        this(layerId, brush, color, points, null);
    }

    public StrokeCommand(String layerId, Brush brush, int color, List<Point> points, String brushJson) {
        this.layerId = layerId;
        this.brush = brush;
        this.color = color;
        this.points = new ArrayList<>(points);
        this.brushJson = brushJson;
    }

    @Override
    public String getLayerId() {
        return layerId;
    }

    public List<Point> getPoints() {
        return points;
    }

    public String getBrushJson() {
        return brushJson;
    }

    @Override
    public void execute(Canvas canvas) {
        if (points.isEmpty()) return;

        if (brushJson != null && !brushJson.isEmpty()) {
            if (executeNative(canvas)) {
                return;
            }
        }

        executeLegacy(canvas);
    }

    @Override
    public void execute(DrawingLayer layer) {
        execute(layer.getBitmap());
    }

    private boolean executeNative(Canvas canvas) {
        NativeBrushEngine engine = new NativeBrushEngine();
        try {
            if (engine.getNativeContext() == 0) return false;

            org.json.JSONObject json = new org.json.JSONObject(brushJson);
            boolean isStamp = json.has("stamp") && !json.optString("stamp").isEmpty();
            boolean followRotation = json.optBoolean("followRotation", false);
            engine.loadBrush(
                (float) json.optDouble("size", 25.0),
                (float) json.optDouble("opacity", 1.0),
                (float) json.optDouble("flow", 1.0),
                (float) json.optDouble("hardness", 0.9),
                (float) json.optDouble("spacing", 0.05),
                (float) json.optDouble("scatter", 0.0),
                (float) json.optDouble("rotation", 0.0),
                (float) json.optDouble("angle", 0.0),
                (float) json.optDouble("randomSize", 0.0),
                (float) json.optDouble("randomOpacity", 0.0),
                (float) json.optDouble("wetness", 0.0),
                json.optBoolean("eraser", false),
                (float) json.optDouble("textureOpacity", 0.0),
                (float) json.optDouble("textureScale", 1.0),
                isStamp,
                followRotation
            );

            if (isStamp) {
                String stampName = json.optString("stamp");
                Bitmap stampBmp = com.animate.engine.StampGenerator.generateStamp(stampName, 128);
                if (stampBmp != null) {
                    engine.setStamp(stampBmp);
                }
            } else {
                engine.releaseStamp();
            }

            String texPath = json.optString("texture", null);
            if (texPath != null && !texPath.isEmpty()) {
                try {
                    android.graphics.Bitmap texBitmap = android.graphics.BitmapFactory.decodeFile(texPath);
                    if (texBitmap != null) {
                        engine.setTexture(texBitmap);
                        texBitmap.recycle();
                    }
                } catch (Exception ignored) {}
            } else {
                engine.releaseTexture();
            }

            engine.setColor(color);

            int w = canvas.getWidth();
            int h = canvas.getHeight();
            Bitmap tempBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            engine.setBitmap(tempBitmap);

            engine.beginStroke();
            Point first = points.get(0);
            float lastX = first.x;
            float lastY = first.y;
            engine.strokeTo(lastX, lastY, 1.0f, 0.0f);

            for (int i = 1; i < points.size(); i++) {
                Point pt = points.get(i);
                float dx = pt.x - lastX;
                float dy = pt.y - lastY;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                float velocity = dist > 0 ? dist / 16.0f : 0;
                engine.strokeTo(pt.x, pt.y, 1.0f, velocity);
                lastX = pt.x;
                lastY = pt.y;
            }
            engine.endStroke();
            engine.releaseBitmap(tempBitmap);

            canvas.drawBitmap(tempBitmap, 0, 0, null);
            tempBitmap.recycle();
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        } finally {
            engine.release();
        }
    }

    private void executeLegacy(Canvas canvas) {
        float size = brush.getSize();
        float spacing = Math.max(0.02f, brush.getSpacing());
        float spacingDistance = size * spacing;

        Bitmap mask = createBrushMask(size, brush.getHardness());
        Paint paint = new Paint();
        paint.setAntiAlias(true);

        if (brush.getType() == Brush.Type.ERASER) {
            paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        } else {
            paint.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        }

        paint.setAlpha((int) (brush.getFlow() * 255));

        float radius = size / 2.0f;
        Point first = points.get(0);

        drawDab(canvas, mask, first.x, first.y, radius, paint);

        float lastX = first.x;
        float lastY = first.y;
        float distanceLeft = 0;

        for (int i = 1; i < points.size(); i++) {
            Point pt = points.get(i);
            float dx = pt.x - lastX;
            float dy = pt.y - lastY;
            float distance = (float) Math.sqrt(dx * dx + dy * dy);

            if (distance > 0) {
                float stepX = dx / distance;
                float stepY = dy / distance;
                float currentDistance = distanceLeft;

                while (currentDistance < distance) {
                    float targetX = lastX + stepX * currentDistance;
                    float targetY = lastY + stepY * currentDistance;
                    drawDab(canvas, mask, targetX, targetY, radius, paint);
                    currentDistance += spacingDistance;
                }

                distanceLeft = currentDistance - distance;
                lastX = pt.x;
                lastY = pt.y;
            }
        }

        mask.recycle();
    }

    public void execute(Bitmap bitmap) {
        if (points.isEmpty()) return;

        if (brushJson != null && !brushJson.isEmpty()) {
            if (executeNativeToBitmap(bitmap)) {
                return;
            }
        }

        Canvas canvas = new Canvas(bitmap);
        executeLegacy(canvas);
    }

    private boolean executeNativeToBitmap(Bitmap bitmap) {
        NativeBrushEngine engine = new NativeBrushEngine();
        try {
            if (engine.getNativeContext() == 0) return false;

            org.json.JSONObject json = new org.json.JSONObject(brushJson);
            boolean isStamp = json.has("stamp") && !json.optString("stamp").isEmpty();
            boolean followRotation = json.optBoolean("followRotation", false);
            engine.loadBrush(
                (float) json.optDouble("size", 25.0),
                (float) json.optDouble("opacity", 1.0),
                (float) json.optDouble("flow", 1.0),
                (float) json.optDouble("hardness", 0.9),
                (float) json.optDouble("spacing", 0.05),
                (float) json.optDouble("scatter", 0.0),
                (float) json.optDouble("rotation", 0.0),
                (float) json.optDouble("angle", 0.0),
                (float) json.optDouble("randomSize", 0.0),
                (float) json.optDouble("randomOpacity", 0.0),
                (float) json.optDouble("wetness", 0.0),
                json.optBoolean("eraser", false),
                (float) json.optDouble("textureOpacity", 0.0),
                (float) json.optDouble("textureScale", 1.0),
                isStamp,
                followRotation
            );

            if (isStamp) {
                String stampName = json.optString("stamp");
                Bitmap stampBmp = com.animate.engine.StampGenerator.generateStamp(stampName, 128);
                if (stampBmp != null) {
                    engine.setStamp(stampBmp);
                }
            } else {
                engine.releaseStamp();
            }

            String texPath = json.optString("texture", null);
            if (texPath != null && !texPath.isEmpty()) {
                try {
                    android.graphics.Bitmap texBitmap = android.graphics.BitmapFactory.decodeFile(texPath);
                    if (texBitmap != null) {
                        engine.setTexture(texBitmap);
                        texBitmap.recycle();
                    }
                } catch (Exception ignored) {}
            } else {
                engine.releaseTexture();
            }

            engine.setColor(color);
            engine.setBitmap(bitmap);

            engine.beginStroke();
            Point first = points.get(0);
            engine.strokeTo(first.x, first.y, 1.0f, 0.0f);

            float lastX = first.x;
            float lastY = first.y;
            for (int i = 1; i < points.size(); i++) {
                Point pt = points.get(i);
                float dx = pt.x - lastX;
                float dy = pt.y - lastY;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                float velocity = dist > 0 ? dist / 16.0f : 0;
                engine.strokeTo(pt.x, pt.y, 1.0f, velocity);
                lastX = pt.x;
                lastY = pt.y;
            }
            engine.endStroke();
            engine.releaseBitmap(bitmap);
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        } finally {
            engine.release();
        }
    }

    private void drawDab(Canvas canvas, Bitmap mask, float x, float y, float radius, Paint paint) {
        if (brush.getType() == Brush.Type.CALLIGRAPHY) {
            canvas.save();
            canvas.translate(x, y);
            canvas.rotate(45f);
            canvas.scale(1.0f, 0.3f);
            canvas.drawBitmap(mask, -radius, -radius, paint);
            canvas.restore();
        } else {
            canvas.drawBitmap(mask, x - radius, y - radius, paint);
        }
    }

    private Bitmap createBrushMask(float size, float hardness) {
        int intSize = Math.max(2, (int) Math.ceil(size));
        Bitmap bitmap = Bitmap.createBitmap(intSize, intSize, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint();
        paint.setAntiAlias(true);

        float radius = size / 2.0f;
        float centerX = intSize / 2.0f;
        float centerY = intSize / 2.0f;

        int[] colors = {Color.BLACK, Color.TRANSPARENT};
        float[] stops = {Math.min(0.99f, hardness), 1.0f};
        android.graphics.RadialGradient gradient = new android.graphics.RadialGradient(
                centerX, centerY, radius, colors, stops, android.graphics.Shader.TileMode.CLAMP);
        paint.setShader(gradient);
        canvas.drawCircle(centerX, centerY, radius, paint);
        return bitmap;
    }
}

package com.animate.engine.tools;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.view.MotionEvent;

import androidx.preference.PreferenceManager;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import com.animate.engine.DrawCanvas;
import com.animate.engine.NativeBrushEngine;
import com.animate.model.Brush;
import com.animate.model.BrushInfo;
import com.animate.model.DrawingLayer;
import com.animate.model.Point;
import com.animate.model.StrokeCommand;

public class PaintTool implements Tool {
    private final DrawCanvas canvas;
    private Brush activeBrush = Brush.createPreset(Brush.Type.PEN, 25f);
    private BrushInfo activeBrushInfo;

    // Cached xfermodes to avoid allocation per stroke
    private static final PorterDuffXfermode XFER_DST_OUT = new PorterDuffXfermode(PorterDuff.Mode.DST_OUT);
    private static final PorterDuffXfermode XFER_SRC_ATOP = new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP);
    private static final PorterDuffColorFilter CF_SRC_IN = new PorterDuffColorFilter(Color.BLACK, PorterDuff.Mode.SRC_IN);

    // Stabilizer
    private float stabilizedX;
    private float stabilizedY;
    private boolean isFirstPoint = true;
    private static final float STABILIZATION_FACTOR = 0.25f;

    // Pressure / Velocity
    private long lastTime = 0;
    private double smoothVelocity = 0;
    private static final double MAX_VELOCITY = 4.0;

    private final List<Point> strokePoints = new ArrayList<>();
    private Bitmap brushMask;
    private Paint paint;
    private float radius;
    private float lastX;
    private float lastY;
    private float distanceLeft = 0;
    private int currentColor = Color.BLACK;

    // Native brush engine
    private NativeBrushEngine nativeEngine;
    private boolean useNativeEngine = false;
    private String currentBrushJson;

    public PaintTool(DrawCanvas canvas) {
        this.canvas = canvas;
    }

    public void setStrokeColor(int color) {
        this.currentColor = color;
        androidx.preference.PreferenceManager.getDefaultSharedPreferences(canvas.getContext())
            .edit()
            .putInt("strokeColor", color)
            .apply();
    }

    public int getStrokeColor() {
        return this.currentColor;
    }

    public Brush getActiveBrush() {
        return activeBrush;
    }

    public void setActiveBrush(Brush brush) {
        this.activeBrush = brush;
        useNativeEngine = false;
        currentBrushJson = null;
        activeBrushInfo = null;
    }

    public void loadBrushInfo(BrushInfo brushInfo) {
        this.activeBrushInfo = brushInfo;
        if (nativeEngine == null || nativeEngine.isReleased()) {
            nativeEngine = new NativeBrushEngine();
        }
        if (nativeEngine.getNativeContext() == 0) {
            useNativeEngine = false;
            return;
        }

        boolean isStamp = brushInfo.isStampBrush();
        boolean loaded = nativeEngine.loadBrush(
            brushInfo.getSize(), brushInfo.getOpacity(), brushInfo.getFlow(),
            brushInfo.getHardness(), brushInfo.getSpacing(), brushInfo.getScatter(),
            brushInfo.getRotation(), brushInfo.getAngle(),
            brushInfo.getRandomSize(), brushInfo.getRandomOpacity(),
            brushInfo.getWetness(), brushInfo.isEraser(),
            brushInfo.getTextureOpacity(), brushInfo.getTextureScale(),
            isStamp, brushInfo.isFollowRotation()
        );

        if (loaded) {
            useNativeEngine = true;
            
            // Handle stamp loading if it is a stamp brush
            if (isStamp) {
                // Generate a stamp bitmap at a reasonable size (e.g. 64x64 or 128x128)
                Bitmap stampBmp = com.animate.engine.StampGenerator.generateStamp(brushInfo.getStamp(), 128);
                if (stampBmp != null) {
                    nativeEngine.setStamp(stampBmp);
                }
            } else {
                nativeEngine.releaseStamp();
            }

            if (brushInfo.getTexture() != null && !brushInfo.getTexture().isEmpty()) {
                try {
                    android.content.res.AssetManager assets = canvas.getContext().getAssets();
                    java.io.InputStream is = assets.open("textures/" + brushInfo.getTexture());
                    Bitmap texBitmap = android.graphics.BitmapFactory.decodeStream(is);
                    is.close();
                    if (texBitmap != null) {
                        nativeEngine.setTexture(texBitmap);
                        texBitmap.recycle();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            } else {
                nativeEngine.releaseTexture();
            }
            try {
                currentBrushJson = brushInfo.toJson().toString();
            } catch (Exception e) {
                currentBrushJson = null;
            }
        } else {
            useNativeEngine = false;
            currentBrushJson = null;
        }
    }

    public boolean isUsingNativeEngine() {
        return useNativeEngine;
    }

    public String getCurrentBrushJson() {
        return currentBrushJson;
    }

    public BrushInfo getActiveBrushInfo() {
        return activeBrushInfo;
    }

    @Override
    public LinkedList<com.animate.model.DrawPath> getToolPaths() {
        return null;
    }

    public void init() {
        currentColor = PreferenceManager.getDefaultSharedPreferences(canvas.getContext()).getInt("strokeColor", Color.BLACK);
    }

    public boolean onTouchEvent(MotionEvent event) {
        DrawingLayer activeLayer = canvas.getActiveLayer();
        if (activeLayer == null || activeLayer.isLocked() || !activeLayer.isVisible()) {
            return false;
        }

        int action = event.getActionMasked();
        float rawX = event.getX();
        float rawY = event.getY();
        Point mapped = canvas.mapPoint(rawX, rawY);

        if (action == MotionEvent.ACTION_DOWN) {
            if (canvas.rulerManager != null) {
                canvas.rulerManager.startStroke(mapped.x, mapped.y);
            }
        }

        if (canvas.rulerManager != null && canvas.rulerManager.getType() != com.animate.engine.RulerManager.Type.NONE) {
            android.graphics.PointF spf = canvas.rulerManager.snapPoint(mapped.x, mapped.y);
            mapped = new Point(spf.x, spf.y);
        }

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                init();
                strokePoints.clear();
                isFirstPoint = true;
                lastTime = event.getEventTime();
                smoothVelocity = 0;
                distanceLeft = 0;

                if (useNativeEngine && nativeEngine != null && !nativeEngine.isReleased()) {
                    boolean isStamp = activeBrushInfo.isStampBrush();
                    nativeEngine.loadBrush(
                        activeBrushInfo.getSize(), activeBrushInfo.getOpacity(), activeBrushInfo.getFlow(),
                        activeBrushInfo.getHardness(), activeBrushInfo.getSpacing(), activeBrushInfo.getScatter(),
                        activeBrushInfo.getRotation(), activeBrushInfo.getAngle(),
                        activeBrushInfo.getRandomSize(), activeBrushInfo.getRandomOpacity(),
                        activeBrushInfo.getWetness(), activeBrushInfo.isEraser(),
                        activeBrushInfo.getTextureOpacity(), activeBrushInfo.getTextureScale(),
                        isStamp, activeBrushInfo.isFollowRotation(), activeLayer.isAlphaLocked()
                    );

                    if (canvas.selectionManager != null && canvas.selectionManager.hasSelection()) {
                        nativeEngine.setSelectionMask(canvas.selectionManager.getSelectionMask());
                    } else {
                        nativeEngine.releaseSelectionMask();
                    }
                    if (canvas.symmetryManager != null) {
                        canvas.symmetryManager.applyToNativeEngine(nativeEngine);
                    }
                    nativeEngine.setColor(currentColor);
                    nativeEngine.beginStroke();
                } else {
                    float size = activeBrush.getSize();
                    brushMask = createBrushMask(size, activeBrush.getHardness());
                    paint = new Paint();
                    paint.setAntiAlias(true);
                    
                    if (activeLayer.isAlphaLocked()) {
                        if (activeBrush.getType() == Brush.Type.ERASER) {
                            // If alpha is locked, erasing does nothing! Set alpha to 0.
                            paint.setAlpha(0);
                        } else {
                            paint.setColorFilter(new PorterDuffColorFilter(currentColor, PorterDuff.Mode.SRC_IN));
                            paint.setXfermode(XFER_SRC_ATOP);
                            paint.setAlpha((int) (activeBrush.getFlow() * 255));
                        }
                    } else {
                        if (activeBrush.getType() == Brush.Type.ERASER) {
                            paint.setXfermode(XFER_DST_OUT);
                        } else {
                            paint.setColorFilter(new PorterDuffColorFilter(currentColor, PorterDuff.Mode.SRC_IN));
                        }
                        paint.setAlpha((int) (activeBrush.getFlow() * 255));
                    }
                    radius = size / 2.0f;
                }

                stabilizedX = mapped.x;
                stabilizedY = mapped.y;
                isFirstPoint = false;

                Point firstPt = new Point(stabilizedX, stabilizedY);
                strokePoints.add(firstPt);

                if (useNativeEngine && nativeEngine != null && !nativeEngine.isReleased()) {
                    renderNativePoint(activeLayer.getBitmap(), stabilizedX, stabilizedY, 1.0f, 0.0f);
                } else {
                    drawDab(activeLayer.getCanvas(), stabilizedX, stabilizedY);
                }

                lastX = stabilizedX;
                lastY = stabilizedY;
                break;

            case MotionEvent.ACTION_MOVE:
                if (isFirstPoint) break;

                stabilizedX = stabilizedX + STABILIZATION_FACTOR * (mapped.x - stabilizedX);
                stabilizedY = stabilizedY + STABILIZATION_FACTOR * (mapped.y - stabilizedY);

                long time = event.getEventTime();
                long dt = time - lastTime;
                float pressure = 1.0f;
                if (dt > 0) {
                    float dx = stabilizedX - lastX;
                    float dy = stabilizedY - lastY;
                    double distance = Math.sqrt(dx * dx + dy * dy);
                    double velocity = distance / dt;
                    smoothVelocity = 0.85 * smoothVelocity + 0.15 * velocity;
                    pressure = (float) Math.max(0.3, 1.2 - (smoothVelocity / MAX_VELOCITY));
                }
                lastTime = time;

                Point movePt = new Point(stabilizedX, stabilizedY);
                strokePoints.add(movePt);

                if (useNativeEngine && nativeEngine != null && !nativeEngine.isReleased()) {
                    renderNativePoint(activeLayer.getBitmap(), stabilizedX, stabilizedY, pressure,
                            (float) (smoothVelocity / MAX_VELOCITY));
                } else {
                    float activeSize = activeBrush.getSize() * pressure;
                    float dx = stabilizedX - lastX;
                    float dy = stabilizedY - lastY;
                    float segmentLength = (float) Math.sqrt(dx * dx + dy * dy);
                    float spacingDistance = activeBrush.getSize() * Math.max(0.02f, activeBrush.getSpacing());

                    if (segmentLength > 0) {
                        float stepX = dx / segmentLength;
                        float stepY = dy / segmentLength;
                        float currentDistance = distanceLeft;

                        while (currentDistance < segmentLength) {
                            float targetX = lastX + stepX * currentDistance;
                            float targetY = lastY + stepY * currentDistance;
                            drawDab(activeLayer.getCanvas(), targetX, targetY);
                            currentDistance += spacingDistance;
                        }

                        distanceLeft = currentDistance - segmentLength;
                    }
                }

                lastX = stabilizedX;
                lastY = stabilizedY;
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (canvas.rulerManager != null) {
                    canvas.rulerManager.endStroke();
                }
                if (useNativeEngine && nativeEngine != null && !nativeEngine.isReleased()) {
                    nativeEngine.endStroke();
                    nativeEngine.releaseSelectionMask();

                    if (action == MotionEvent.ACTION_UP && !strokePoints.isEmpty()) {
                        StrokeCommand command = new StrokeCommand(
                                activeLayer.getId(), activeBrush, currentColor, strokePoints, currentBrushJson);
                        canvas.historyManager.saveCommand(command);
                    }
                } else {
                    if (brushMask != null) {
                        brushMask.recycle();
                        brushMask = null;
                    }
                    if (!strokePoints.isEmpty() && action == MotionEvent.ACTION_UP) {
                        StrokeCommand command = new StrokeCommand(
                                activeLayer.getId(), activeBrush, currentColor, strokePoints, currentBrushJson);
                        canvas.historyManager.saveCommand(command);
                    }
                }
                strokePoints.clear();
                canvas.postInvalidate();
                break;
        }
        return true;
    }

    private void renderNativePoint(Bitmap layerBitmap, float x, float y,
                                   float pressure, float velocity) {
        if (!nativeEngine.setBitmap(layerBitmap)) {
            return;
        }
        try {
            nativeEngine.strokeTo(x, y, pressure, velocity);
        } finally {
            // Unlock after every touch sample so Canvas can upload the changed pixels.
            nativeEngine.releaseBitmap(layerBitmap);
        }
    }

    private void drawDab(Canvas layerCanvas, float x, float y) {
        if (brushMask == null) return;
        boolean hasSel = canvas.selectionManager != null && canvas.selectionManager.hasSelection();
        List<android.graphics.PointF> symPoints;
        if (canvas.symmetryManager != null) {
            symPoints = canvas.symmetryManager.applySymmetry(x, y);
        } else {
            symPoints = new java.util.ArrayList<>();
            symPoints.add(new android.graphics.PointF(x, y));
        }

        for (android.graphics.PointF pt : symPoints) {
            if (hasSel) {
                layerCanvas.save();
                layerCanvas.clipPath(canvas.selectionManager.getSelectionPath());
            }
            if (activeBrush.getType() == Brush.Type.CALLIGRAPHY) {
                layerCanvas.save();
                layerCanvas.translate(pt.x, pt.y);
                layerCanvas.rotate(45f);
                layerCanvas.scale(1.0f, 0.3f);
                layerCanvas.drawBitmap(brushMask, -radius, -radius, paint);
                layerCanvas.restore();
            } else {
                layerCanvas.drawBitmap(brushMask, pt.x - radius, pt.y - radius, paint);
            }
            if (hasSel) {
                layerCanvas.restore();
            }
        }
    }

    private Bitmap createBrushMask(float size, float hardness) {
        int intSize = Math.max(2, (int) Math.ceil(size));
        Bitmap bitmap = Bitmap.createBitmap(intSize, intSize, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint p = new Paint();
        p.setAntiAlias(true);

        float r = size / 2.0f;
        float centerX = intSize / 2.0f;
        float centerY = intSize / 2.0f;

        int[] colors = {Color.BLACK, Color.TRANSPARENT};
        float[] stops = {Math.min(0.99f, hardness), 1.0f};
        android.graphics.RadialGradient gradient = new android.graphics.RadialGradient(
                centerX, centerY, r, colors, stops, android.graphics.Shader.TileMode.CLAMP);
        p.setShader(gradient);
        canvas.drawCircle(centerX, centerY, r, p);
        return bitmap;
    }

    public void destroy() {
        if (nativeEngine != null && !nativeEngine.isReleased()) {
            nativeEngine.release();
        }
        nativeEngine = null;
        useNativeEngine = false;
        currentBrushJson = null;
    }

    public boolean allowVersionBackup() {
        return false;
    }
}

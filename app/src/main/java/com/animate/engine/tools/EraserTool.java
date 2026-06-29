package com.animate.engine.tools;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.view.MotionEvent;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import com.animate.engine.DrawCanvas;
import com.animate.model.Brush;
import com.animate.model.DrawingLayer;
import com.animate.model.Point;
import com.animate.model.StrokeCommand;

public class EraserTool implements Tool {
    private final DrawCanvas canvas;
    private final Brush activeBrush = Brush.createPreset(Brush.Type.ERASER, 30f);
    
    // Stabilizer
    private float stabilizedX;
    private float stabilizedY;
    private boolean isFirstPoint = true;
    private static final float STABILIZATION_FACTOR = 0.25f; // Stabilizer weight
    
    // Pressure / Velocity
    private long lastTime = 0;
    private double smoothVelocity = 0;
    private static final double MAX_VELOCITY = 4.0; // max velocity in px/ms
    
    private final List<Point> strokePoints = new ArrayList<>();
    private Bitmap brushMask;
    private Paint paint;
    private float radius;
    private float lastX;
    private float lastY;
    private float distanceLeft = 0;

    // Cached xfermode
    private static final PorterDuffXfermode XFER_DST_OUT = new PorterDuffXfermode(PorterDuff.Mode.DST_OUT);

    public EraserTool(DrawCanvas canvas) {
        this.canvas = canvas;
    }

    public Brush getActiveBrush() {
        return activeBrush;
    }

    @Override
    public LinkedList<com.animate.model.DrawPath> getToolPaths() {
        return null;
    }

    public void init() {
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

                // Pre-render the brush mask once at the start of the stroke
                float size = activeBrush.getSize();
                brushMask = createBrushMask(size, activeBrush.getHardness());
                
                paint = new Paint();
                paint.setAntiAlias(true);
                if (activeLayer.isAlphaLocked()) {
                    paint.setAlpha(0);
                } else {
                    paint.setXfermode(XFER_DST_OUT);
                    paint.setAlpha((int) (activeBrush.getFlow() * 255));
                }
                radius = size / 2.0f;

                // Process first point
                stabilizedX = mapped.x;
                stabilizedY = mapped.y;
                isFirstPoint = false;
                
                Point firstPt = new Point(stabilizedX, stabilizedY);
                strokePoints.add(firstPt);
                
                // Draw first dab
                drawDab(activeLayer.getCanvas(), stabilizedX, stabilizedY);
                
                lastX = stabilizedX;
                lastY = stabilizedY;
                break;

            case MotionEvent.ACTION_MOVE:
                if (isFirstPoint) break;
                
                // Stabilization
                stabilizedX = stabilizedX + STABILIZATION_FACTOR * (mapped.x - stabilizedX);
                stabilizedY = stabilizedY + STABILIZATION_FACTOR * (mapped.y - stabilizedY);

                // Pressure simulation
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

                // Scale size according to simulated pressure
                float activeSize = activeBrush.getSize() * pressure;
                Point movePt = new Point(stabilizedX, stabilizedY);
                strokePoints.add(movePt);

                // Stamp dabs along the segment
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
                    lastX = stabilizedX;
                    lastY = stabilizedY;
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (canvas.rulerManager != null) {
                    canvas.rulerManager.endStroke();
                }
                if (brushMask != null) {
                    brushMask.recycle();
                    brushMask = null;
                }
                if (!strokePoints.isEmpty() && action == MotionEvent.ACTION_UP) {
                    // Create and save stroke command to history manager
                    StrokeCommand command = new StrokeCommand(activeLayer.getId(), activeBrush, Color.TRANSPARENT, strokePoints);
                    canvas.historyManager.saveCommand(command);
                }
                strokePoints.clear();
                break;
        }
        return true;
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
            layerCanvas.drawBitmap(brushMask, pt.x - radius, pt.y - radius, paint);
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

    public boolean allowVersionBackup() {
        return false;
    }
}

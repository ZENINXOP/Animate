package com.animate.engine.tools;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.MotionEvent;

import java.util.LinkedList;

import com.animate.engine.DrawCanvas;
import com.animate.model.DrawingCommand;
import com.animate.model.DrawingLayer;
import com.animate.model.Point;

public class GradientTool implements Tool {
    public enum Type {
        LINEAR, RADIAL, ANGLE, DIAMOND
    }

    private final DrawCanvas canvas;
    private Type gradientType = Type.LINEAR;

    // Custom colors & stops
    private int[] colors = {Color.RED, Color.YELLOW, Color.BLUE};
    private float[] positions = {0.0f, 0.5f, 1.0f};

    // Touch gesture tracking
    private Point startPoint = new Point(0, 0);
    private Point endPoint = new Point(0, 0);
    private boolean isDrawing = false;

    public GradientTool(DrawCanvas canvas) {
        this.canvas = canvas;
    }

    public Type getGradientType() { return gradientType; }
    public void setGradientType(Type gradientType) { this.gradientType = gradientType; }

    public int[] getColors() { return colors; }
    public void setColors(int[] colors) { this.colors = colors; }

    public float[] getPositions() { return positions; }
    public void setPositions(float[] positions) { this.positions = positions; }

    @Override
    public LinkedList<com.animate.model.DrawPath> getToolPaths() {
        return null;
    }

    public void init() {
        isDrawing = false;
    }

    public boolean onTouchEvent(MotionEvent event) {
        DrawingLayer activeLayer = canvas.getActiveLayer();
        if (activeLayer == null || activeLayer.isLocked() || !activeLayer.isVisible()) {
            return false;
        }

        int action = event.getActionMasked();
        Point mapped = canvas.mapPoint(event.getX(), event.getY());

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                startPoint.set(mapped.x, mapped.y);
                endPoint.set(mapped.x, mapped.y);
                isDrawing = true;
                break;

            case MotionEvent.ACTION_MOVE:
                if (isDrawing) {
                    endPoint.set(mapped.x, mapped.y);
                    canvas.invalidate();
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (isDrawing) {
                    isDrawing = false;
                    bakeGradient(activeLayer);
                    canvas.invalidate();
                }
                break;
        }
        return true;
    }

    private void bakeGradient(DrawingLayer layer) {
        final Bitmap beforeState = Bitmap.createBitmap(layer.getBitmap());
        final String layerId = layer.getId();

        Canvas c = layer.getCanvas();
        c.save();
        if (canvas.selectionManager != null && canvas.selectionManager.hasSelection()) {
            c.clipPath(canvas.selectionManager.getSelectionPath());
        }

        // Draw active gradient on layer canvas
        drawGradientInternal(c, startPoint, endPoint, layer.getBitmap().getWidth(), layer.getBitmap().getHeight());
        c.restore();

        final Bitmap afterState = Bitmap.createBitmap(layer.getBitmap());
        DrawingCommand cmd = new DrawingCommand() {
            @Override
            public String getLayerId() {
                return layerId;
            }
            @Override
            public void execute(Canvas canvas) {
                Paint p = new Paint();
                p.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC));
                canvas.drawBitmap(afterState, 0, 0, p);
            }
            @Override
            public void execute(DrawingLayer layer) {
                execute(layer.getCanvas());
            }
            @Override
            public String getName() {
                return "Gradient Fill (" + gradientType.name() + ")";
            }
        };
        canvas.historyManager.saveCommand(cmd);
    }

    public void drawSelection(Canvas c, Paint paint) {
        if (isDrawing) {
            // Draw interactive preview line and gradient on screen overlay
            int w = (int) canvas.documentSize.x;
            int h = (int) canvas.documentSize.y;
            drawGradientInternal(c, startPoint, endPoint, w, h);

            // Draw line handle connection
            paint.reset();
            paint.setAntiAlias(true);
            paint.setStrokeWidth(3f / canvas.getScaleFactor());
            paint.setColor(Color.WHITE);
            paint.setStyle(Paint.Style.STROKE);
            c.drawLine(startPoint.x, startPoint.y, endPoint.x, endPoint.y, paint);

            paint.setColor(Color.parseColor("#4488FF"));
            c.drawCircle(startPoint.x, startPoint.y, 8f / canvas.getScaleFactor(), paint);
            c.drawCircle(endPoint.x, endPoint.y, 8f / canvas.getScaleFactor(), paint);
        }
    }

    private void drawGradientInternal(Canvas c, Point start, Point end, int docWidth, int docHeight) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.FILL);

        float dx = end.x - start.x;
        float dy = end.y - start.y;
        float distance = (float) Math.hypot(dx, dy);

        if (distance < 1.0f) {
            // Fallback to solid color if drag distance is 0
            paint.setColor(colors[0]);
            c.drawRect(0, 0, docWidth, docHeight, paint);
            return;
        }

        Shader shader = null;
        switch (gradientType) {
            case LINEAR:
                shader = new android.graphics.LinearGradient(
                        start.x, start.y, end.x, end.y,
                        colors, positions, Shader.TileMode.CLAMP);
                break;

            case RADIAL:
                shader = new android.graphics.RadialGradient(
                        start.x, start.y, distance,
                        colors, positions, Shader.TileMode.CLAMP);
                break;

            case ANGLE:
                // SweepGradient centered at start
                shader = new android.graphics.SweepGradient(
                        start.x, start.y, colors, positions);
                break;

            case DIAMOND:
                // Draw a Diamond gradient: we can achieve this using a custom Shader
                // or approximate it by drawing multiple concentric diamond paths.
                // Doing concentric diamond path rendering is extremely fast and gives a perfect visual result!
                drawConcentricDiamonds(c, start, distance, colors, positions);
                return;
        }

        if (shader != null) {
            paint.setShader(shader);
            
            if (gradientType == Type.ANGLE) {
                // Rotate canvas around start point to align sweep angle with end point direction
                c.save();
                double angle = Math.toDegrees(Math.atan2(dy, dx));
                c.rotate((float) angle, start.x, start.y);
                c.drawRect(0, 0, docWidth, docHeight, paint);
                c.restore();
            } else {
                c.drawRect(0, 0, docWidth, docHeight, paint);
            }
        }
    }

    private void drawConcentricDiamonds(Canvas c, Point center, float radius, int[] colors, float[] positions) {
        // Draw 40 nested concentric diamond shapes to simulate a smooth diamond gradient shader
        int steps = 40;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.FILL);

        // Sort positions and colors to ensure correct order
        for (int i = steps; i >= 0; i--) {
            float t = (float) i / steps;
            
            // Interpolate color at position t
            int color = interpolateColor(t, colors, positions);
            paint.setColor(color);

            float currentRadius = radius * t;
            Path diamondPath = new Path();
            diamondPath.moveTo(center.x, center.y - currentRadius); // top
            diamondPath.lineTo(center.x + currentRadius, center.y); // right
            diamondPath.lineTo(center.x, center.y + currentRadius); // bottom
            diamondPath.lineTo(center.x - currentRadius, center.y); // left
            diamondPath.close();

            c.drawPath(diamondPath, paint);
        }
    }

    private int interpolateColor(float t, int[] colors, float[] positions) {
        if (t <= positions[0]) return colors[0];
        if (t >= positions[positions.length - 1]) return colors[colors.length - 1];

        // Find containing interval
        for (int i = 0; i < positions.length - 1; i++) {
            if (t >= positions[i] && t <= positions[i + 1]) {
                float progress = (t - positions[i]) / (positions[i + 1] - positions[i]);
                int c1 = colors[i];
                int c2 = colors[i + 1];

                int a = (int) (Color.alpha(c1) + progress * (Color.alpha(c2) - Color.alpha(c1)));
                int r = (int) (Color.red(c1) + progress * (Color.red(c2) - Color.red(c1)));
                int g = (int) (Color.green(c1) + progress * (Color.green(c2) - Color.green(c1)));
                int b = (int) (Color.blue(c1) + progress * (Color.blue(c2) - Color.blue(c1)));

                return Color.argb(a, r, g, b);
            }
        }
        return colors[0];
    }

    public boolean allowVersionBackup() {
        return false;
    }
}

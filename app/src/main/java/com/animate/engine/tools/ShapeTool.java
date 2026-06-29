package com.animate.engine.tools;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;

import java.util.LinkedList;

import com.animate.engine.DrawCanvas;
import com.animate.model.DrawingCommand;
import com.animate.model.DrawingLayer;
import com.animate.model.Point;

public class ShapeTool implements Tool {
    public enum Type {
        LINE, RECTANGLE, ROUNDED_RECTANGLE, CIRCLE, ELLIPSE, TRIANGLE, POLYGON, ARROW, STAR
    }

    private final DrawCanvas canvas;
    private Type shapeType = Type.LINE;

    // Parameters
    private boolean fillEnabled = false;
    private boolean strokeEnabled = true;
    private float strokeWidth = 8f;
    private int fillColor = Color.parseColor("#4488FF");
    private int strokeColor = Color.BLACK;
    private float opacity = 1.0f;

    // Shape-specific parameters
    private float cornerRadius = 20f;
    private int polygonSides = 5;
    private int starPoints = 5;
    private float starInnerRadiusRatio = 0.4f;

    // Touch gesture tracking
    private Point startPoint = new Point(0, 0);
    private Point currentPoint = new Point(0, 0);
    private boolean isDrawing = false;

    public ShapeTool(DrawCanvas canvas) {
        this.canvas = canvas;
    }

    public Type getShapeType() {
        return shapeType;
    }

    public void setShapeType(Type shapeType) {
        this.shapeType = shapeType;
    }

    public boolean isFillEnabled() {
        return fillEnabled;
    }

    public void setFillEnabled(boolean fillEnabled) {
        this.fillEnabled = fillEnabled;
    }

    public boolean isStrokeEnabled() {
        return strokeEnabled;
    }

    public void setStrokeEnabled(boolean strokeEnabled) {
        this.strokeEnabled = strokeEnabled;
    }

    public float getStrokeWidth() {
        return strokeWidth;
    }

    public void setStrokeWidth(float strokeWidth) {
        this.strokeWidth = strokeWidth;
    }

    public int getFillColor() {
        return fillColor;
    }

    public void setFillColor(int fillColor) {
        this.fillColor = fillColor;
    }

    public int getStrokeColor() {
        return strokeColor;
    }

    public void setStrokeColor(int strokeColor) {
        this.strokeColor = strokeColor;
    }

    public float getOpacity() {
        return opacity;
    }

    public void setOpacity(float opacity) {
        this.opacity = opacity;
    }

    public float getCornerRadius() {
        return cornerRadius;
    }

    public void setCornerRadius(float cornerRadius) {
        this.cornerRadius = cornerRadius;
    }

    public int getPolygonSides() {
        return polygonSides;
    }

    public void setPolygonSides(int polygonSides) {
        this.polygonSides = polygonSides;
    }

    public int getStarPoints() {
        return starPoints;
    }

    public void setStarPoints(int starPoints) {
        this.starPoints = starPoints;
    }

    public float getStarInnerRadiusRatio() {
        return starInnerRadiusRatio;
    }

    public void setStarInnerRadiusRatio(float starInnerRadiusRatio) {
        this.starInnerRadiusRatio = starInnerRadiusRatio;
    }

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
                currentPoint.set(mapped.x, mapped.y);
                isDrawing = true;
                break;

            case MotionEvent.ACTION_MOVE:
                if (isDrawing) {
                    currentPoint.set(mapped.x, mapped.y);
                    canvas.invalidate();
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (isDrawing) {
                    isDrawing = false;
                    bakeShape(activeLayer);
                    canvas.invalidate();
                }
                break;
        }
        return true;
    }

    private void bakeShape(DrawingLayer layer) {
        // Save history state first
        final Bitmap beforeState = Bitmap.createBitmap(layer.getBitmap());
        final String layerId = layer.getId();

        Canvas c = layer.getCanvas();
        c.save();
        if (canvas.selectionManager != null && canvas.selectionManager.hasSelection()) {
            c.clipPath(canvas.selectionManager.getSelectionPath());
        }

        // Render the shape onto the layer canvas
        drawShapeInternal(c, startPoint, currentPoint);
        c.restore();

        final Bitmap afterState = Bitmap.createBitmap(layer.getBitmap());

        DrawingCommand cmd = new DrawingCommand() {
            @Override
            public String getLayerId() {
                return layerId;
            }
            @Override
            public void execute(Canvas canvas) {
                // Re-render baked shape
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
                return "Draw " + shapeType.name();
            }
        };
        canvas.historyManager.saveCommand(cmd);
    }

    public void drawSelection(Canvas c, Paint paint) {
        if (isDrawing) {
            // Draw interactive shape preview on the overlay canvas
            drawShapeInternal(c, startPoint, currentPoint);
        }
    }

    private void drawShapeInternal(Canvas c, Point start, Point end) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setAlpha((int) (opacity * 255));

        float left = Math.min(start.x, end.x);
        float top = Math.min(start.y, end.y);
        float right = Math.max(start.x, end.x);
        float bottom = Math.max(start.y, end.y);
        float w = right - left;
        float h = bottom - top;

        if (fillEnabled) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(fillColor);
            drawShapeGeometry(c, paint, start, end, left, top, right, bottom, w, h);
        }

        if (strokeEnabled) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(strokeColor);
            paint.setStrokeWidth(strokeWidth);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            drawShapeGeometry(c, paint, start, end, left, top, right, bottom, w, h);
        }
    }

    private void drawShapeGeometry(Canvas c, Paint paint, Point start, Point end,
                                   float left, float top, float right, float bottom,
                                   float w, float h) {
        switch (shapeType) {
            case LINE:
                c.drawLine(start.x, start.y, end.x, end.y, paint);
                break;

            case RECTANGLE:
                c.drawRect(left, top, right, bottom, paint);
                break;

            case ROUNDED_RECTANGLE:
                c.drawRoundRect(left, top, right, bottom, cornerRadius, cornerRadius, paint);
                break;

            case CIRCLE:
                float cx = start.x;
                float cy = start.y;
                float r = (float) Math.hypot(end.x - start.x, end.y - start.y);
                c.drawCircle(cx, cy, r, paint);
                break;

            case ELLIPSE:
                c.drawOval(left, top, right, bottom, paint);
                break;

            case TRIANGLE:
                Path tri = new Path();
                tri.moveTo(left + w / 2f, top);
                tri.lineTo(right, bottom);
                tri.lineTo(left, bottom);
                tri.close();
                c.drawPath(tri, paint);
                break;

            case POLYGON:
                Path poly = new Path();
                float px = start.x;
                float py = start.y;
                float pr = (float) Math.hypot(end.x - start.x, end.y - start.y);
                for (int i = 0; i < polygonSides; i++) {
                    double angle = 2.0 * Math.PI * i / polygonSides - Math.PI / 2;
                    float vx = (float) (px + pr * Math.cos(angle));
                    float vy = (float) (py + pr * Math.sin(angle));
                    if (i == 0) {
                        poly.moveTo(vx, vy);
                    } else {
                        poly.lineTo(vx, vy);
                    }
                }
                poly.close();
                c.drawPath(poly, paint);
                break;

            case ARROW:
                drawArrow(c, paint, start, end);
                break;

            case STAR:
                drawStar(c, paint, start, end);
                break;
        }
    }

    private void drawArrow(Canvas c, Paint paint, Point start, Point end) {
        c.drawLine(start.x, start.y, end.x, end.y, paint);

        // Arrow head lines
        double angle = Math.atan2(end.y - start.y, end.x - start.x);
        float headLength = Math.max(20f, (float) Math.hypot(end.x - start.x, end.y - start.y) * 0.15f);
        double headAngle = Math.PI / 6.0; // 30 degrees

        float h1x = (float) (end.x - headLength * Math.cos(angle - headAngle));
        float h1y = (float) (end.y - headLength * Math.sin(angle - headAngle));
        float h2x = (float) (end.x - headLength * Math.cos(angle + headAngle));
        float h2y = (float) (end.y - headLength * Math.sin(angle + headAngle));

        if (paint.getStyle() == Paint.Style.FILL) {
            Path head = new Path();
            head.moveTo(end.x, end.y);
            head.lineTo(h1x, h1y);
            head.lineTo(h2x, h2y);
            head.close();
            c.drawPath(head, paint);
        } else {
            c.drawLine(end.x, end.y, h1x, h1y, paint);
            c.drawLine(end.x, end.y, h2x, h2y, paint);
        }
    }

    private void drawStar(Canvas c, Paint paint, Point start, Point end) {
        Path path = new Path();
        float cx = start.x;
        float cy = start.y;
        float r1 = (float) Math.hypot(end.x - start.x, end.y - start.y);
        float r2 = r1 * starInnerRadiusRatio;

        int totalPoints = starPoints * 2;
        for (int i = 0; i < totalPoints; i++) {
            double angle = Math.PI * i / starPoints - Math.PI / 2;
            float r = (i % 2 == 0) ? r1 : r2;
            float vx = (float) (cx + r * Math.cos(angle));
            float vy = (float) (cy + r * Math.sin(angle));
            if (i == 0) {
                path.moveTo(vx, vy);
            } else {
                path.lineTo(vx, vy);
            }
        }
        path.close();
        c.drawPath(path, paint);
    }

    @Override
    public boolean allowVersionBackup() {
        return false;
    }
}

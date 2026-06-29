package com.animate.engine;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.PointF;

import java.util.ArrayList;
import java.util.List;

public class SymmetryManager {
    public enum Type {
        NONE, HORIZONTAL, VERTICAL, TWO_AXIS, RADIAL, KALEIDOSCOPE
    }

    private Type type = Type.NONE;
    private final PointF center = new PointF();
    private int divisions = 6;
    private final float documentWidth;
    private final float documentHeight;

    public SymmetryManager(float docWidth, float docHeight) {
        this.documentWidth = docWidth;
        this.documentHeight = docHeight;
        this.center.set(docWidth / 2f, docHeight / 2f);
    }

    public Type getType() {
        return type;
    }

    public void setType(Type type) {
        this.type = type;
    }

    public PointF getCenter() {
        return center;
    }

    public void setCenter(float x, float y) {
        this.center.set(x, y);
    }

    public int getDivisions() {
        return divisions;
    }

    public void setDivisions(int divisions) {
        this.divisions = Math.max(2, divisions);
    }

    public void applyToNativeEngine(NativeBrushEngine nativeEngine) {
        if (nativeEngine == null || nativeEngine.isReleased()) return;
        nativeEngine.setSymmetry(type.ordinal(), center.x, center.y, divisions);
    }

    public List<PointF> applySymmetry(float x, float y) {
        List<PointF> points = new ArrayList<>();
        points.add(new PointF(x, y));

        if (type == Type.NONE) {
            return points;
        }

        float cx = center.x;
        float cy = center.y;

        if (type == Type.HORIZONTAL) {
            points.add(new PointF(x, cy - (y - cy)));
        } else if (type == Type.VERTICAL) {
            points.add(new PointF(cx - (x - cx), y));
        } else if (type == Type.TWO_AXIS) {
            points.add(new PointF(cx - (x - cx), y));
            points.add(new PointF(x, cy - (y - cy)));
            points.add(new PointF(cx - (x - cx), cy - (y - cy)));
        } else if (type == Type.RADIAL) {
            float dx = x - cx;
            float dy = y - cy;
            float r = (float) Math.hypot(dx, dy);
            float baseAngle = (float) Math.atan2(dy, dx);
            for (int i = 1; i < divisions; i++) {
                double angle = baseAngle + 2.0 * Math.PI * i / divisions;
                points.add(new PointF(cx + (float) (r * Math.cos(angle)), cy + (float) (r * Math.sin(angle))));
            }
        } else if (type == Type.KALEIDOSCOPE) {
            float dx = x - cx;
            float dy = y - cy;
            float r = (float) Math.hypot(dx, dy);
            float baseAngle = (float) Math.atan2(dy, dx);
            for (int i = 0; i < divisions; i++) {
                double angle = baseAngle + 2.0 * Math.PI * i / divisions;
                if (i > 0) {
                    points.add(new PointF(cx + (float) (r * Math.cos(angle)), cy + (float) (r * Math.sin(angle))));
                }
                double refAngle = -baseAngle + 2.0 * Math.PI * i / divisions;
                points.add(new PointF(cx + (float) (r * Math.cos(refAngle)), cy + (float) (r * Math.sin(refAngle))));
            }
        }

        return points;
    }

    public void drawSymmetryGuides(Canvas canvas, Paint paint, float scale) {
        if (type == Type.NONE) return;

        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f / scale);
        paint.setColor(Color.parseColor("#4488FF"));
        paint.setPathEffect(new DashPathEffect(new float[]{10, 10}, 0));

        float cx = center.x;
        float cy = center.y;

        if (type == Type.HORIZONTAL || type == Type.TWO_AXIS) {
            canvas.drawLine(0, cy, documentWidth, cy, paint);
        }
        if (type == Type.VERTICAL || type == Type.TWO_AXIS) {
            canvas.drawLine(cx, 0, cx, documentHeight, paint);
        }
        if (type == Type.RADIAL || type == Type.KALEIDOSCOPE) {
            // Draw sector lines radiating from center
            float maxR = (float) Math.hypot(documentWidth, documentHeight);
            for (int i = 0; i < divisions; i++) {
                double angle = 2.0 * Math.PI * i / divisions;
                float rx = cx + (float) (maxR * Math.cos(angle));
                float ry = cy + (float) (maxR * Math.sin(angle));
                canvas.drawLine(cx, cy, rx, ry, paint);
            }
        }

        // Draw small center handle indicator
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.parseColor("#4488FF"));
        canvas.drawCircle(cx, cy, 8f / scale, paint);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(cx, cy, 4f / scale, paint);
    }
}

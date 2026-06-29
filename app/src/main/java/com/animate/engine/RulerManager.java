package com.animate.engine;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.view.MotionEvent;

public class RulerManager {
    public enum Type {
        NONE, STRAIGHT_LINE, CURVE, PARALLEL, PERSPECTIVE, CIRCLE
    }

    private Type type = Type.NONE;

    // Control handles
    private final PointF p1 = new PointF(300, 300);
    private final PointF p2 = new PointF(700, 300);
    private final PointF p3 = new PointF(500, 600); // Curve control point

    // Snap anchor point for current stroke
    private final PointF strokeStartPoint = new PointF();
    private boolean strokeStarted = false;

    private int activeHandleIndex = -1; // -1: none, 1: p1, 2: p2, 3: p3

    private final float documentWidth;
    private final float documentHeight;

    public RulerManager(float docWidth, float docHeight) {
        this.documentWidth = docWidth;
        this.documentHeight = docHeight;
        
        // Default positions
        p1.set(docWidth * 0.25f, docHeight * 0.5f);
        p2.set(docWidth * 0.75f, docHeight * 0.5f);
        p3.set(docWidth * 0.5f, docHeight * 0.75f);
    }

    public Type getType() {
        return type;
    }

    public void setType(Type type) {
        this.type = type;
        strokeStarted = false;
    }

    public PointF getP1() { return p1; }
    public PointF getP2() { return p2; }
    public PointF getP3() { return p3; }

    public void startStroke(float x, float y) {
        strokeStartPoint.set(x, y);
        strokeStarted = true;
    }

    public void endStroke() {
        strokeStarted = false;
    }

    public PointF snapPoint(float x, float y) {
        if (type == Type.NONE) {
            return new PointF(x, y);
        }

        PointF snapped = new PointF(x, y);

        switch (type) {
            case CIRCLE:
                // Circle centered at P1 with radius = distance(P1, P2)
                float cx = p1.x;
                float cy = p1.y;
                float r = (float) Math.hypot(p2.x - p1.x, p2.y - p1.y);
                float dx = x - cx;
                float dy = y - cy;
                float dist = (float) Math.hypot(dx, dy);
                if (dist > 0.001f) {
                    snapped.x = cx + dx * r / dist;
                    snapped.y = cy + dy * r / dist;
                }
                break;

            case STRAIGHT_LINE:
                // Project point onto line passing through P1 and P2
                projectPointToLine(x, y, p1, p2, snapped);
                break;

            case PARALLEL:
                // Lines parallel to P1-P2 line.
                // Snap relative to the start point of this stroke.
                if (strokeStarted) {
                    // Line direction vector
                    float ux = p2.x - p1.x;
                    float uy = p2.y - p1.y;
                    float len2 = ux * ux + uy * uy;
                    if (len2 > 0.001f) {
                        float vx = x - strokeStartPoint.x;
                        float vy = y - strokeStartPoint.y;
                        float t = (vx * ux + vy * uy) / len2;
                        snapped.x = strokeStartPoint.x + t * ux;
                        snapped.y = strokeStartPoint.y + t * uy;
                    }
                }
                break;

            case PERSPECTIVE:
                // Snap to radial lines passing through Vanishing Point (P1).
                // Snap line is defined by P1 and the stroke start coordinate.
                if (strokeStarted) {
                    projectPointToLine(x, y, p1, strokeStartPoint, snapped);
                }
                break;

            case CURVE:
                // Quadratic Bezier curve from P1 to P2 with control point P3.
                // Sample 50 points to find the closest snapped coordinate.
                float minDist = Float.MAX_VALUE;
                for (int i = 0; i <= 50; i++) {
                    float t = (float) i / 50f;
                    float mt = 1.0f - t;
                    // Bezier formula: (1-t)^2 * P0 + 2*(1-t)*t * P1 + t^2 * P2
                    float bx = mt * mt * p1.x + 2f * mt * t * p3.x + t * t * p2.x;
                    float by = mt * mt * p1.y + 2f * mt * t * p3.y + t * t * p2.y;
                    float d = (float) Math.hypot(x - bx, y - by);
                    if (d < minDist) {
                        minDist = d;
                        snapped.x = bx;
                        snapped.y = by;
                    }
                }
                break;
        }

        return snapped;
    }

    private void projectPointToLine(float px, float py, PointF l1, PointF l2, PointF outPoint) {
        float ux = l2.x - l1.x;
        float uy = l2.y - l1.y;
        float len2 = ux * ux + uy * uy;
        if (len2 > 0.001f) {
            float vx = px - l1.x;
            float vy = py - l1.y;
            float t = (vx * ux + vy * uy) / len2;
            outPoint.x = l1.x + t * ux;
            outPoint.y = l1.y + t * uy;
        }
    }

    public boolean handleTouchEvent(MotionEvent event, float scale) {
        if (type == Type.NONE) return false;

        // Safeguard scale to prevent division by zero or negative bounds
        if (Float.isNaN(scale) || scale <= 0.0001f) {
            scale = 1.0f;
        }

        int action = event.getActionMasked();
        float rx = event.getX();
        float ry = event.getY();

        // Safeguard coordinate values from NaN/Infinity before updating positions
        if (Float.isNaN(rx) || Float.isInfinite(rx) || Float.isNaN(ry) || Float.isInfinite(ry)) {
            return false;
        }
        
        // Grab handle checks
        float toleranceRadius = 32f / scale;

        if (action == MotionEvent.ACTION_DOWN) {
            activeHandleIndex = -1;
            if (Math.hypot(rx - p1.x, ry - p1.y) < toleranceRadius) {
                activeHandleIndex = 1;
                return true;
            }
            if (Math.hypot(rx - p2.x, ry - p2.y) < toleranceRadius) {
                activeHandleIndex = 2;
                return true;
            }
            if (type == Type.CURVE && Math.hypot(rx - p3.x, ry - p3.y) < toleranceRadius) {
                activeHandleIndex = 3;
                return true;
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (activeHandleIndex == 1) {
                p1.set(rx, ry);
                return true;
            } else if (activeHandleIndex == 2) {
                p2.set(rx, ry);
                return true;
            } else if (activeHandleIndex == 3) {
                p3.set(rx, ry);
                return true;
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            activeHandleIndex = -1;
        }

        return false;
    }

    public void drawRulerGuides(Canvas canvas, Paint paint, float scale) {
        if (type == Type.NONE) return;

        // Safeguard scale to prevent division by zero, Infinity, or negative bounds
        if (Float.isNaN(scale) || scale <= 0.0001f) {
            scale = 1.0f;
        }

        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f / scale);
        paint.setColor(Color.parseColor("#88E04000"));
        paint.setPathEffect(new DashPathEffect(new float[]{10, 10}, 0));

        switch (type) {
            case CIRCLE:
                float r = (float) Math.hypot(p2.x - p1.x, p2.y - p1.y);
                canvas.drawCircle(p1.x, p1.y, r, paint);
                break;

            case STRAIGHT_LINE:
            case PARALLEL:
                // Draw infinite straight line helper
                float dx = p2.x - p1.x;
                float dy = p2.y - p1.y;
                float len = (float) Math.hypot(dx, dy);
                if (len > 0.001f) {
                    float ux = dx / len;
                    float uy = dy / len;
                    canvas.drawLine(p1.x - ux * 2000, p1.y - uy * 2000, p2.x + ux * 2000, p2.y + uy * 2000, paint);
                }
                break;

            case PERSPECTIVE:
                // Draw multiple radial guides from VP (P1)
                float vpx = p1.x;
                float vpy = p1.y;
                for (int i = 0; i < 8; i++) {
                    double angle = Math.PI * i / 4.0;
                    float rx = vpx + (float) (2000 * Math.cos(angle));
                    float ry = vpy + (float) (2000 * Math.sin(angle));
                    canvas.drawLine(vpx, vpy, rx, ry, paint);
                }
                break;

            case CURVE:
                Path curvePath = new Path();
                curvePath.moveTo(p1.x, p1.y);
                curvePath.quadTo(p3.x, p3.y, p2.x, p2.y);
                canvas.drawPath(curvePath, paint);
                
                // Draw control lines to P3
                paint.setColor(Color.parseColor("#44E04000"));
                canvas.drawLine(p1.x, p1.y, p3.x, p3.y, paint);
                canvas.drawLine(p2.x, p2.y, p3.x, p3.y, paint);
                break;
        }

        // Draw active handle circles
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.parseColor("#E04000"));

        canvas.drawCircle(p1.x, p1.y, 10f / scale, paint);
        canvas.drawCircle(p2.x, p2.y, 10f / scale, paint);
        
        paint.setColor(Color.WHITE);
        canvas.drawCircle(p1.x, p1.y, 5f / scale, paint);
        canvas.drawCircle(p2.x, p2.y, 5f / scale, paint);

        if (type == Type.CURVE) {
            paint.setColor(Color.parseColor("#E04000"));
            canvas.drawCircle(p3.x, p3.y, 10f / scale, paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(p3.x, p3.y, 5f / scale, paint);
        }
    }
}

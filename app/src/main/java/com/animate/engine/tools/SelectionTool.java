package com.animate.engine.tools;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import com.animate.engine.DrawCanvas;
import com.animate.engine.NativeLib;
import com.animate.engine.SelectionManager;
import com.animate.model.DrawingLayer;
import com.animate.model.Point;

public class SelectionTool implements Tool {
    public enum Type {
        RECTANGLE, ELLIPSE, FREEHAND, POLYGON, MAGIC_WAND, COLOR
    }

    private final DrawCanvas canvas;
    private Type selectionType = Type.RECTANGLE;
    private SelectionManager.Mode selectionMode = SelectionManager.Mode.REPLACE;
    private int tolerance = 20;
    private boolean contiguous = true;

    // Gesture tracking
    private Point touchDown = new Point(0, 0);
    private Point currentTouch = new Point(0, 0);
    private boolean isDrawing = false;
    private final Path tempPath = new Path();

    // Polygon selection vertices
    private final List<Point> polyVertices = new ArrayList<>();

    public SelectionTool(DrawCanvas canvas) {
        this.canvas = canvas;
    }

    public Type getSelectionType() {
        return selectionType;
    }

    public void setSelectionType(Type selectionType) {
        this.selectionType = selectionType;
        polyVertices.clear();
        isDrawing = false;
        canvas.invalidate();
    }

    public SelectionManager.Mode getSelectionMode() {
        return selectionMode;
    }

    public void setSelectionMode(SelectionManager.Mode selectionMode) {
        this.selectionMode = selectionMode;
    }

    public int getTolerance() {
        return tolerance;
    }

    public void setTolerance(int tolerance) {
        this.tolerance = tolerance;
    }

    public boolean isContiguous() {
        return contiguous;
    }

    public void setContiguous(boolean contiguous) {
        this.contiguous = contiguous;
    }

    @Override
    public LinkedList<com.animate.model.DrawPath> getToolPaths() {
        return null;
    }

    public void init() {
        polyVertices.clear();
        isDrawing = false;
    }

    public void commitSelection() {
        // Selection is stored persistently in DrawCanvas.selectionManager.
        // There is no need to commit/bake cut bitmap inside SelectionTool anymore.
    }

    public boolean onTouchEvent(MotionEvent event) {
        DrawingLayer activeLayer = canvas.getActiveLayer();
        if (activeLayer == null || activeLayer.isLocked() || !activeLayer.isVisible()) {
            return false;
        }

        int action = event.getActionMasked();
        Point mapped = canvas.mapPoint(event.getX(), event.getY());

        switch (selectionType) {
            case RECTANGLE:
            case ELLIPSE:
                handleDragShape(action, mapped);
                break;
            case FREEHAND:
                handleFreehand(action, mapped);
                break;
            case POLYGON:
                handlePolygon(action, mapped);
                break;
            case MAGIC_WAND:
            case COLOR:
                if (action == MotionEvent.ACTION_DOWN) {
                    handlePixelSelection(mapped, activeLayer);
                }
                break;
        }
        return true;
    }

    private void handleDragShape(int action, Point mapped) {
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                touchDown.set(mapped.x, mapped.y);
                currentTouch.set(mapped.x, mapped.y);
                isDrawing = true;
                break;
            case MotionEvent.ACTION_MOVE:
                if (isDrawing) {
                    currentTouch.set(mapped.x, mapped.y);
                    canvas.invalidate();
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (isDrawing) {
                    isDrawing = false;
                    float left = Math.min(touchDown.x, currentTouch.x);
                    float top = Math.min(touchDown.y, currentTouch.y);
                    float right = Math.max(touchDown.x, currentTouch.x);
                    float bottom = Math.max(touchDown.y, currentTouch.y);
                    RectF rect = new RectF(left, top, right, bottom);

                    if (rect.width() > 3 && rect.height() > 3) {
                        if (selectionType == Type.RECTANGLE) {
                            canvas.selectionManager.selectRect(rect, selectionMode);
                        } else {
                            canvas.selectionManager.selectEllipse(rect, selectionMode);
                        }
                    }
                    canvas.invalidate();
                }
                break;
        }
    }

    private void handleFreehand(int action, Point mapped) {
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                touchDown.set(mapped.x, mapped.y);
                tempPath.reset();
                tempPath.moveTo(mapped.x, mapped.y);
                isDrawing = true;
                break;
            case MotionEvent.ACTION_MOVE:
                if (isDrawing) {
                    tempPath.lineTo(mapped.x, mapped.y);
                    canvas.invalidate();
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (isDrawing) {
                    isDrawing = false;
                    tempPath.close();
                    canvas.selectionManager.selectPath(tempPath, selectionMode);
                    canvas.invalidate();
                }
                break;
        }
    }

    private void handlePolygon(int action, Point mapped) {
        if (action == MotionEvent.ACTION_DOWN) {
            // Check double-tap or click near the start point to close
            if (!polyVertices.isEmpty()) {
                Point start = polyVertices.get(0);
                double dist = Math.hypot(mapped.x - start.x, mapped.y - start.y);
                if (dist < 15.0f / canvas.getScaleFactor()) {
                    // Close polygon
                    closePolygon();
                    return;
                }
            }
            polyVertices.add(mapped);
            canvas.invalidate();
        }
    }

    private void closePolygon() {
        if (polyVertices.size() >= 3) {
            Path path = new Path();
            Point first = polyVertices.get(0);
            path.moveTo(first.x, first.y);
            for (int i = 1; i < polyVertices.size(); i++) {
                Point pt = polyVertices.get(i);
                path.lineTo(pt.x, pt.y);
            }
            path.close();
            canvas.selectionManager.selectPath(path, selectionMode);
        }
        polyVertices.clear();
        canvas.invalidate();
    }

    private void handlePixelSelection(Point mapped, DrawingLayer layer) {
        int x = (int) mapped.x;
        int y = (int) mapped.y;
        Bitmap layerBmp = layer.getBitmap();
        int w = layerBmp.getWidth();
        int h = layerBmp.getHeight();
        if (x < 0 || x >= w || y < 0 || y >= h) {
            return;
        }

        Bitmap mask = canvas.selectionManager.getSelectionMask();
        int[] maskPixels = new int[w * h];
        int colorToBeReplaced = layerBmp.getPixel(x, y);

        if (selectionType == Type.MAGIC_WAND) {
            if (contiguous) {
                // Contiguous scanline fill using JavaFillAlgorithm (from Catrobat/Paintroid)
                float colorToleranceThreshold = 510f * tolerance / 100f;
                JavaFillAlgorithm fillAlgorithm = new JavaFillAlgorithm();
                fillAlgorithm.setParameters(layerBmp, new android.graphics.Point(x, y), colorToBeReplaced, colorToleranceThreshold);
                fillAlgorithm.performFilling();
                boolean[][] filledPixels = fillAlgorithm.getFilledPixels();

                for (int cy = 0; cy < h; cy++) {
                    int rowOffset = cy * w;
                    for (int cx = 0; cx < w; cx++) {
                        if (filledPixels[cy][cx]) {
                            maskPixels[rowOffset + cx] = 0xFF000000;
                        }
                    }
                }
            } else {
                // Non-contiguous color selection
                int[] refPixels = new int[w * h];
                layerBmp.getPixels(refPixels, 0, w, 0, 0, w, h);
                
                float colorToleranceThreshold = 510f * tolerance / 100f;
                float colorToleranceThresholdSquared = colorToleranceThreshold * colorToleranceThreshold;
                
                int refRed = android.graphics.Color.red(colorToBeReplaced);
                int refGreen = android.graphics.Color.green(colorToBeReplaced);
                int refBlue = android.graphics.Color.blue(colorToBeReplaced);
                int refAlpha = android.graphics.Color.alpha(colorToBeReplaced);
                
                for (int i = 0; i < w * h; i++) {
                    int pixel = refPixels[i];
                    if (pixel == colorToBeReplaced) {
                        maskPixels[i] = 0xFF000000;
                    } else if (colorToleranceThreshold > 0) {
                        int rDiff = android.graphics.Color.red(pixel) - refRed;
                        int gDiff = android.graphics.Color.green(pixel) - refGreen;
                        int bDiff = android.graphics.Color.blue(pixel) - refBlue;
                        int aDiff = android.graphics.Color.alpha(pixel) - refAlpha;
                        if (rDiff * rDiff + gDiff * gDiff + bDiff * bDiff + aDiff * aDiff <= colorToleranceThresholdSquared) {
                            maskPixels[i] = 0xFF000000;
                        }
                    }
                }
            }
        } else {
            // COLOR_SELECT
            int[] refPixels = new int[w * h];
            layerBmp.getPixels(refPixels, 0, w, 0, 0, w, h);
            
            float colorToleranceThreshold = 510f * tolerance / 100f;
            float colorToleranceThresholdSquared = colorToleranceThreshold * colorToleranceThreshold;
            
            int refRed = android.graphics.Color.red(colorToBeReplaced);
            int refGreen = android.graphics.Color.green(colorToBeReplaced);
            int refBlue = android.graphics.Color.blue(colorToBeReplaced);
            int refAlpha = android.graphics.Color.alpha(colorToBeReplaced);
            
            for (int i = 0; i < w * h; i++) {
                int pixel = refPixels[i];
                if (pixel == colorToBeReplaced) {
                    maskPixels[i] = 0xFF000000;
                } else if (colorToleranceThreshold > 0) {
                    int rDiff = android.graphics.Color.red(pixel) - refRed;
                    int gDiff = android.graphics.Color.green(pixel) - refGreen;
                    int bDiff = android.graphics.Color.blue(pixel) - refBlue;
                    int aDiff = android.graphics.Color.alpha(pixel) - refAlpha;
                    if (rDiff * rDiff + gDiff * gDiff + bDiff * bDiff + aDiff * aDiff <= colorToleranceThresholdSquared) {
                        maskPixels[i] = 0xFF000000;
                    }
                }
            }
        }
        mask.setPixels(maskPixels, 0, w, 0, 0, w, h);

        // Trace bounding box from selection mask and update vector selectionPath so outlines draw on screen
        updatePathFromSelectionMask();
        canvas.invalidate();
    }

    private void updatePathFromSelectionMask() {
        SelectionManager sm = canvas.selectionManager;
        int w = sm.getWidth();
        int h = sm.getHeight();
        byte[] pixels = new byte[w * h];
        sm.getSelectionMask().copyPixelsToBuffer(java.nio.ByteBuffer.wrap(pixels));

        int minX = w, maxX = -1, minY = h, maxY = -1;
        for (int y = 0; y < h; y++) {
            int offset = y * w;
            for (int x = 0; x < w; x++) {
                if ((pixels[offset + x] & 0xFF) > 0) {
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }

        if (maxX >= 0) {
            Path path = new Path();
            path.addRect(minX, minY, maxX + 1, maxY + 1, Path.Direction.CW);
            sm.getSelectionPath().set(path);
        } else {
            sm.getSelectionPath().reset();
        }
    }

    public void drawSelection(Canvas c, Paint paint) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f / canvas.getScaleFactor());
        paint.setColor(Color.parseColor("#0088FF"));
        paint.setPathEffect(new DashPathEffect(new float[]{10, 10}, 0));

        if (isDrawing) {
            if (selectionType == Type.RECTANGLE) {
                float left = Math.min(touchDown.x, currentTouch.x);
                float top = Math.min(touchDown.y, currentTouch.y);
                float right = Math.max(touchDown.x, currentTouch.x);
                float bottom = Math.max(touchDown.y, currentTouch.y);
                c.drawRect(left, top, right, bottom, paint);
            } else if (selectionType == Type.ELLIPSE) {
                float left = Math.min(touchDown.x, currentTouch.x);
                float top = Math.min(touchDown.y, currentTouch.y);
                float right = Math.max(touchDown.x, currentTouch.x);
                float bottom = Math.max(touchDown.y, currentTouch.y);
                c.drawOval(left, top, right, bottom, paint);
            } else if (selectionType == Type.FREEHAND) {
                c.drawPath(tempPath, paint);
            }
        }

        // Draw polygon segment paths
        if (selectionType == Type.POLYGON && !polyVertices.isEmpty()) {
            paint.setPathEffect(null);
            paint.setColor(Color.CYAN);
            paint.setStrokeWidth(3f / canvas.getScaleFactor());
            
            for (int i = 0; i < polyVertices.size() - 1; i++) {
                Point p1 = polyVertices.get(i);
                Point p2 = polyVertices.get(i + 1);
                c.drawLine(p1.x, p1.y, p2.x, p2.y, paint);
            }
            
            // Draw handle circles on each vertex
            paint.setStyle(Paint.Style.FILL);
            for (Point pt : polyVertices) {
                c.drawCircle(pt.x, pt.y, 6f / canvas.getScaleFactor(), paint);
            }
        }
    }

    public boolean allowVersionBackup() {
        return false;
    }
}

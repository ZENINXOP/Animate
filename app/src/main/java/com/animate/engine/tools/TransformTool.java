package com.animate.engine.tools;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;

import java.util.LinkedList;

import com.animate.engine.DrawCanvas;
import com.animate.model.DrawingCommand;
import com.animate.model.DrawingLayer;
import com.animate.model.Point;

public class TransformTool implements Tool {
    public enum Mode {
        FREE, WARP, MESH_WARP, PERSPECTIVE
    }

    private final DrawCanvas canvas;
    private Mode transformMode = Mode.FREE;

    // Bitmap states
    private Bitmap sourceBitmap = null;
    private Bitmap targetBitmap = null;
    private RectF initialBounds = new RectF();

    // Transformation variables
    private final Matrix transformMatrix = new Matrix();
    private float translateX = 0;
    private float translateY = 0;
    private float scaleX = 1;
    private float scaleY = 1;
    private float rotationAngle = 0;

    // Perspective vertices (4 corners)
    private final float[] srcCorners = new float[8];
    private final float[] dstCorners = new float[8];

    // Mesh Warp vertices (4x4 grid -> 16 points)
    private static final int MESH_WIDTH = 3;
    private static final int MESH_HEIGHT = 3;
    private static final int VERTEX_COUNT = (MESH_WIDTH + 1) * (MESH_HEIGHT + 1);
    private float[] srcVertices;
    private float[] dstVertices;

    // Handles & interaction
    private Point touchDown = new Point(0, 0);
    private Point dragDown = new Point(0, 0);
    private float initialAngle = 0;
    private float initialDistance = 1;

    private int activeHandleIndex = -1; // -1: none, 0-7: scaling handles, 8: rotation, 9+: mesh/perspective vertices
    private boolean isDragging = false;

    public TransformTool(DrawCanvas canvas) {
        this.canvas = canvas;
    }

    public Mode getTransformMode() {
        return transformMode;
    }

    public void setTransformMode(Mode transformMode) {
        commitTransform();
        this.transformMode = transformMode;
        init();
    }

    @Override
    public LinkedList<com.animate.model.DrawPath> getToolPaths() {
        return null;
    }

    public void init() {
        DrawingLayer activeLayer = canvas.getActiveLayer();
        if (activeLayer == null) return;

        // Reset parameters
        translateX = 0;
        translateY = 0;
        scaleX = 1;
        scaleY = 1;
        rotationAngle = 0;
        isDragging = false;
        activeHandleIndex = -1;

        Bitmap srcBmp = activeLayer.getBitmap();
        int w = srcBmp.getWidth();
        int h = srcBmp.getHeight();

        boolean hasSelection = canvas.selectionManager != null && canvas.selectionManager.hasSelection();
        if (hasSelection) {
            // Cut out selected pixels bounded by selection path/bounds
            RectF bounds = new RectF();
            canvas.selectionManager.getSelectionPath().computeBounds(bounds, true);
            int left = Math.max(0, (int) bounds.left);
            int top = Math.max(0, (int) bounds.top);
            int right = Math.min(w, (int) bounds.right);
            int bottom = Math.min(h, (int) bounds.bottom);

            int bw = right - left;
            int bh = bottom - top;
            if (bw <= 0 || bh <= 0) return;

            initialBounds.set(left, top, right, bottom);
            sourceBitmap = Bitmap.createBitmap(srcBmp, left, top, bw, bh);

            // Copy with transparency mask
            targetBitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            Canvas tempCanvas = new Canvas(targetBitmap);
            Paint maskPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            
            // Draw original pixels masked by selection mask alpha
            tempCanvas.drawBitmap(sourceBitmap, 0, 0, null);
            
            // Clear source pixels from the layer inside selection path
            Canvas layerCanvas = activeLayer.getCanvas();
            Paint clearPaint = new Paint();
            clearPaint.setAntiAlias(true);
            clearPaint.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR));
            layerCanvas.drawPath(canvas.selectionManager.getSelectionPath(), clearPaint);
        } else {
            // Transform entire layer
            initialBounds.set(0, 0, w, h);
            sourceBitmap = Bitmap.createBitmap(srcBmp);
            targetBitmap = Bitmap.createBitmap(srcBmp);

            // Temporarily clear active layer to allow preview drawing
            Canvas layerCanvas = activeLayer.getCanvas();
            layerCanvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR);
        }

        // Initialize Perspective corners
        srcCorners[0] = initialBounds.left;   srcCorners[1] = initialBounds.top;
        srcCorners[2] = initialBounds.right;  srcCorners[3] = initialBounds.top;
        srcCorners[4] = initialBounds.right;  srcCorners[5] = initialBounds.bottom;
        srcCorners[6] = initialBounds.left;   srcCorners[7] = initialBounds.bottom;
        System.arraycopy(srcCorners, 0, dstCorners, 0, 8);

        // Initialize Mesh vertices
        srcVertices = new float[VERTEX_COUNT * 2];
        dstVertices = new float[VERTEX_COUNT * 2];
        int idx = 0;
        for (int y = 0; y <= MESH_HEIGHT; y++) {
            float fy = (float) y / MESH_HEIGHT;
            float py = initialBounds.top + fy * initialBounds.height();
            for (int x = 0; x <= MESH_WIDTH; x++) {
                float fx = (float) x / MESH_WIDTH;
                float px = initialBounds.left + fx * initialBounds.width();
                srcVertices[idx] = px;
                srcVertices[idx + 1] = py;
                idx += 2;
            }
        }
        System.arraycopy(srcVertices, 0, dstVertices, 0, VERTEX_COUNT * 2);
        canvas.invalidate();
    }

    public void flipHorizontal() {
        scaleX *= -1;
        canvas.invalidate();
    }

    public void flipVertical() {
        scaleY *= -1;
        canvas.invalidate();
    }

    public void commitTransform() {
        if (targetBitmap == null) return;
        DrawingLayer activeLayer = canvas.getActiveLayer();
        if (activeLayer == null) return;

        Canvas c = activeLayer.getCanvas();
        c.save();

        if (transformMode == Mode.FREE) {
            c.concat(getTransformMatrixInternal());
            c.drawBitmap(targetBitmap, 0, 0, null);
        } else if (transformMode == Mode.PERSPECTIVE) {
            Matrix pm = new Matrix();
            // Scale and map corners
            float[] localSrc = { 0, 0, targetBitmap.getWidth(), 0, targetBitmap.getWidth(), targetBitmap.getHeight(), 0, targetBitmap.getHeight() };
            pm.setPolyToPoly(localSrc, 0, dstCorners, 0, 4);
            c.concat(pm);
            c.drawBitmap(targetBitmap, 0, 0, null);
        } else if (transformMode == Mode.WARP || transformMode == Mode.MESH_WARP) {
            // Draw warped mesh directly onto layer canvas
            c.drawBitmapMesh(targetBitmap, MESH_WIDTH, MESH_HEIGHT, dstVertices, 0, null, 0, null);
        }

        c.restore();

        // Save Transform Command to History stack
        final Bitmap savedBmp = Bitmap.createBitmap(activeLayer.getBitmap());
        final String layerId = activeLayer.getId();
        
        DrawingCommand cmd = new DrawingCommand() {
            @Override
            public String getLayerId() {
                return layerId;
            }
            @Override
            public void execute(Canvas canvas) {
                // Re-render transformed state directly from the baked copy
                Paint p = new Paint();
                p.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC));
                canvas.drawBitmap(savedBmp, 0, 0, p);
            }
            @Override
            public void execute(DrawingLayer layer) {
                execute(layer.getCanvas());
            }
        };
        canvas.historyManager.saveCommand(cmd);

        // Recycle local buffers
        if (sourceBitmap != null) {
            sourceBitmap.recycle();
            sourceBitmap = null;
        }
        if (targetBitmap != null) {
            targetBitmap.recycle();
            targetBitmap = null;
        }
        canvas.invalidate();
    }

    private Matrix getTransformMatrixInternal() {
        Matrix m = new Matrix();
        m.postTranslate(-targetBitmap.getWidth() / 2f, -targetBitmap.getHeight() / 2f);
        m.postScale(scaleX, scaleY);
        m.postRotate(rotationAngle);
        float cx = initialBounds.centerX() + translateX;
        float cy = initialBounds.centerY() + translateY;
        m.postTranslate(cx, cy);
        return m;
    }

    public boolean onTouchEvent(MotionEvent event) {
        DrawingLayer activeLayer = canvas.getActiveLayer();
        if (activeLayer == null || activeLayer.isLocked() || targetBitmap == null) {
            return false;
        }

        int action = event.getActionMasked();
        Point mapped = canvas.mapPoint(event.getX(), event.getY());

        // Multi-touch rotation & scaling in FREE transform mode
        if (event.getPointerCount() >= 2 && transformMode == Mode.FREE) {
            if (action == MotionEvent.ACTION_POINTER_DOWN) {
                initialDistance = (float) Math.hypot(event.getX(1) - event.getX(0), event.getY(1) - event.getY(0));
                initialAngle = (float) Math.toDegrees(Math.atan2(event.getY(1) - event.getY(0), event.getX(1) - event.getX(0)));
            } else if (action == MotionEvent.ACTION_MOVE) {
                float dist = (float) Math.hypot(event.getX(1) - event.getX(0), event.getY(1) - event.getY(0));
                float angle = (float) Math.toDegrees(Math.atan2(event.getY(1) - event.getY(0), event.getX(1) - event.getX(0)));

                scaleX *= (dist / initialDistance);
                scaleY *= (dist / initialDistance);
                rotationAngle += (angle - initialAngle);

                initialDistance = dist;
                initialAngle = angle;
                canvas.invalidate();
            }
            return true;
        }

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                activeHandleIndex = getHitHandle(mapped);
                touchDown.set(mapped.x, mapped.y);
                dragDown.set(mapped.x, mapped.y);
                isDragging = true;
                break;

            case MotionEvent.ACTION_MOVE:
                if (isDragging) {
                    float dx = mapped.x - dragDown.x;
                    float dy = mapped.y - dragDown.y;

                    if (activeHandleIndex == -1) {
                        // Translation
                        translateX += dx;
                        translateY += dy;
                        // Move perspective or mesh points if in those modes
                        if (transformMode == Mode.PERSPECTIVE) {
                            for (int i = 0; i < 8; i += 2) {
                                dstCorners[i] += dx;
                                dstCorners[i+1] += dy;
                            }
                        } else if (transformMode == Mode.WARP || transformMode == Mode.MESH_WARP) {
                            for (int i = 0; i < VERTEX_COUNT * 2; i += 2) {
                                dstVertices[i] += dx;
                                dstVertices[i+1] += dy;
                            }
                        }
                    } else if (transformMode == Mode.FREE) {
                        handleFreeTransformDrag(mapped, dx, dy);
                    } else if (transformMode == Mode.PERSPECTIVE) {
                        int idx = (activeHandleIndex - 9) * 2;
                        dstCorners[idx] += dx;
                        dstCorners[idx + 1] += dy;
                    } else if (transformMode == Mode.WARP || transformMode == Mode.MESH_WARP) {
                        int idx = (activeHandleIndex - 9) * 2;
                        dstVertices[idx] += dx;
                        dstVertices[idx + 1] += dy;
                    }

                    dragDown.set(mapped.x, mapped.y);
                    canvas.invalidate();
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                isDragging = false;
                activeHandleIndex = -1;
                break;
        }
        return true;
    }

    private void handleFreeTransformDrag(Point mapped, float dx, float dy) {
        if (activeHandleIndex == 8) {
            // Rotate handle
            float cx = initialBounds.centerX() + translateX;
            float cy = initialBounds.centerY() + translateY;
            double currentAngle = Math.toDegrees(Math.atan2(mapped.y - cy, mapped.x - cx));
            rotationAngle = (float) (currentAngle - 90);
        } else {
            // Drag corner to scale
            float scaleFactor = 1.0f + dx / initialBounds.width();
            scaleX *= scaleFactor;
            scaleY *= scaleFactor;
        }
    }

    private int getHitHandle(Point pt) {
        float scale = canvas.getScaleFactor();
        float toleranceRadius = 24f / scale;

        if (transformMode == Mode.PERSPECTIVE) {
            for (int i = 0; i < 4; i++) {
                double dist = Math.hypot(pt.x - dstCorners[i * 2], pt.y - dstCorners[i * 2 + 1]);
                if (dist < toleranceRadius) return 9 + i;
            }
        } else if (transformMode == Mode.WARP || transformMode == Mode.MESH_WARP) {
            for (int i = 0; i < VERTEX_COUNT; i++) {
                double dist = Math.hypot(pt.x - dstVertices[i * 2], pt.y - dstVertices[i * 2 + 1]);
                if (dist < toleranceRadius) return 9 + i;
            }
        } else if (transformMode == Mode.FREE) {
            // Check rotation handle (placed above top center)
            float cx = initialBounds.centerX() + translateX;
            float cy = initialBounds.centerY() + translateY;
            // Approximate top center
            float rx = cx;
            float ry = initialBounds.top - 40 / scale + translateY;
            if (Math.hypot(pt.x - rx, pt.y - ry) < toleranceRadius) {
                return 8;
            }

            // Check corner scale handles
            float[] corners = {
                initialBounds.left, initialBounds.top,
                initialBounds.right, initialBounds.top,
                initialBounds.right, initialBounds.bottom,
                initialBounds.left, initialBounds.bottom
            };
            Matrix m = getTransformMatrixInternal();
            float[] mappedCorners = new float[8];
            // Get local corners
            float[] local = {
                0, 0,
                targetBitmap.getWidth(), 0,
                targetBitmap.getWidth(), targetBitmap.getHeight(),
                0, targetBitmap.getHeight()
            };
            m.mapPoints(mappedCorners, local);
            for (int i = 0; i < 4; i++) {
                if (Math.hypot(pt.x - mappedCorners[i * 2], pt.y - mappedCorners[i * 2 + 1]) < toleranceRadius) {
                    return i;
                }
            }
        }
        return -1;
    }

    public void drawSelection(Canvas c, Paint paint) {
        if (targetBitmap == null) return;

        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f / canvas.getScaleFactor());

        float scale = canvas.getScaleFactor();

        if (transformMode == Mode.FREE) {
            c.save();
            c.concat(getTransformMatrixInternal());
            c.drawBitmap(targetBitmap, 0, 0, null);

            // Bounding box border
            paint.setColor(Color.parseColor("#0088FF"));
            c.drawRect(0, 0, targetBitmap.getWidth(), targetBitmap.getHeight(), paint);

            // Corner handles
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            float hr = 6f / scale;
            c.drawCircle(0, 0, hr, paint);
            c.drawCircle(targetBitmap.getWidth(), 0, hr, paint);
            c.drawCircle(targetBitmap.getWidth(), targetBitmap.getHeight(), hr, paint);
            c.drawCircle(0, targetBitmap.getHeight(), hr, paint);

            // Stroke rotation handle line
            paint.setColor(Color.parseColor("#0088FF"));
            paint.setStyle(Paint.Style.STROKE);
            c.drawLine(targetBitmap.getWidth() / 2f, 0, targetBitmap.getWidth() / 2f, -30 / scale, paint);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            c.drawCircle(targetBitmap.getWidth() / 2f, -30 / scale, hr, paint);

            c.restore();
        } else if (transformMode == Mode.PERSPECTIVE) {
            c.save();
            Matrix pm = new Matrix();
            float[] localSrc = { 0, 0, targetBitmap.getWidth(), 0, targetBitmap.getWidth(), targetBitmap.getHeight(), 0, targetBitmap.getHeight() };
            pm.setPolyToPoly(localSrc, 0, dstCorners, 0, 4);
            c.concat(pm);
            c.drawBitmap(targetBitmap, 0, 0, null);
            c.restore();

            // Draw interactive borders
            paint.setColor(Color.parseColor("#0088FF"));
            c.drawLine(dstCorners[0], dstCorners[1], dstCorners[2], dstCorners[3], paint);
            c.drawLine(dstCorners[2], dstCorners[3], dstCorners[4], dstCorners[5], paint);
            c.drawLine(dstCorners[4], dstCorners[5], dstCorners[6], dstCorners[7], paint);
            c.drawLine(dstCorners[6], dstCorners[7], dstCorners[0], dstCorners[1], paint);

            // Corner handles
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            float hr = 6f / scale;
            for (int i = 0; i < 4; i++) {
                c.drawCircle(dstCorners[i * 2], dstCorners[i * 2 + 1], hr, paint);
            }
        } else if (transformMode == Mode.WARP || transformMode == Mode.MESH_WARP) {
            c.drawBitmapMesh(targetBitmap, MESH_WIDTH, MESH_HEIGHT, dstVertices, 0, null, 0, null);

            // Draw grid lines
            paint.setColor(Color.parseColor("#4488FF"));
            paint.setAlpha(128);
            for (int y = 0; y <= MESH_HEIGHT; y++) {
                for (int x = 0; x < MESH_WIDTH; x++) {
                    int i1 = (y * (MESH_WIDTH + 1) + x) * 2;
                    int i2 = i1 + 2;
                    c.drawLine(dstVertices[i1], dstVertices[i1+1], dstVertices[i2], dstVertices[i2+1], paint);
                }
            }
            for (int x = 0; x <= MESH_WIDTH; x++) {
                for (int y = 0; y < MESH_HEIGHT; y++) {
                    int i1 = (y * (MESH_WIDTH + 1) + x) * 2;
                    int i2 = i1 + (MESH_WIDTH + 1) * 2;
                    c.drawLine(dstVertices[i1], dstVertices[i1+1], dstVertices[i2], dstVertices[i2+1], paint);
                }
            }

            // Draw interactive handles
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            float hr = 5f / scale;
            for (int i = 0; i < VERTEX_COUNT; i++) {
                // If in standard warp mode, only corner and edge handles are draggable.
                // In mesh warp mode, ALL vertices are interactive.
                if (transformMode == Mode.WARP) {
                    int x = i % (MESH_WIDTH + 1);
                    int y = i / (MESH_WIDTH + 1);
                    boolean isEdge = (x == 0 || x == MESH_WIDTH || y == 0 || y == MESH_HEIGHT);
                    if (!isEdge) continue;
                }
                c.drawCircle(dstVertices[i * 2], dstVertices[i * 2 + 1], hr, paint);
            }
        }
    }

    public boolean allowVersionBackup() {
        return false;
    }
}

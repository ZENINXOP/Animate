package com.animate.engine;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;

public class SelectionManager {
    public enum Mode {
        REPLACE, ADD, SUBTRACT
    }

    private final int width;
    private final int height;
    private Bitmap selectionMask;
    private Canvas maskCanvas;
    private final Paint paint;

    // Vector path representing the selection shape for contour rendering on canvas
    private final Path selectionPath;

    public SelectionManager(int width, int height) {
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        this.selectionMask = Bitmap.createBitmap(this.width, this.height, Bitmap.Config.ALPHA_8);
        this.maskCanvas = new Canvas(this.selectionMask);
        this.paint = new Paint();
        this.paint.setAntiAlias(true);
        this.selectionPath = new Path();
        clearMask();
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public Bitmap getSelectionMask() {
        return selectionMask;
    }

    public Path getSelectionPath() {
        return selectionPath;
    }

    public synchronized boolean hasSelection() {
        // Sample down or keep a flag, or check if selectionPath is empty
        return !selectionPath.isEmpty();
    }

    public synchronized void deselect() {
        clearMask();
        selectionPath.reset();
    }

    public synchronized void selectAll() {
        selectionPath.reset();
        selectionPath.addRect(0, 0, width, height, Path.Direction.CW);
        
        paint.reset();
        paint.setColor(Color.WHITE);
        paint.setStyle(Paint.Style.FILL);
        maskCanvas.drawRect(0, 0, width, height, paint);
    }

    public synchronized void invert() {
        // Invert vector path
        Path inversePath = new Path();
        inversePath.addRect(0, 0, width, height, Path.Direction.CW);
        inversePath.op(selectionPath, Path.Op.DIFFERENCE);
        selectionPath.set(inversePath);

        // Invert alpha mask using SRC_OUT blending
        Bitmap inverted = Bitmap.createBitmap(width, height, Bitmap.Config.ALPHA_8);
        Canvas c = new Canvas(inverted);
        Paint p = new Paint();
        p.setAntiAlias(true);
        p.setColor(Color.WHITE);
        p.setStyle(Paint.Style.FILL);
        c.drawRect(0, 0, width, height, p);
        
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        c.drawBitmap(selectionMask, 0, 0, p);

        selectionMask.recycle();
        selectionMask = inverted;
        maskCanvas = new Canvas(selectionMask);
    }

    public synchronized void selectRect(RectF rect, Mode mode) {
        prepareCanvasMode(mode);
        paint.setColor(Color.WHITE);
        paint.setStyle(Paint.Style.FILL);
        maskCanvas.drawRect(rect, paint);

        updateVectorPath(new Path() {{
            addRect(rect, Direction.CW);
        }}, mode);
    }

    public synchronized void selectEllipse(RectF rect, Mode mode) {
        prepareCanvasMode(mode);
        paint.setColor(Color.WHITE);
        paint.setStyle(Paint.Style.FILL);
        maskCanvas.drawOval(rect, paint);

        updateVectorPath(new Path() {{
            addOval(rect, Direction.CW);
        }}, mode);
    }

    public synchronized void selectPath(Path path, Mode mode) {
        prepareCanvasMode(mode);
        paint.setColor(Color.WHITE);
        paint.setStyle(Paint.Style.FILL);
        maskCanvas.drawPath(path, paint);

        updateVectorPath(path, mode);
    }

    public synchronized void feather(int radius) {
        if (radius <= 0) return;
        
        // Fast horizontal & vertical box blur on the ALPHA_8 pixels
        byte[] pixels = new byte[width * height];
        selectionMask.copyPixelsToBuffer(java.nio.ByteBuffer.wrap(pixels));
        
        byte[] blurred = new byte[width * height];
        boxBlur(pixels, blurred, width, height, radius);
        
        selectionMask.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(blurred));
    }

    public synchronized void expand(int pixels) {
        if (pixels <= 0) return;
        morphology(true, pixels);
    }

    public synchronized void shrink(int pixels) {
        if (pixels <= 0) return;
        morphology(false, pixels);
    }

    private void clearMask() {
        maskCanvas.drawColor(0, PorterDuff.Mode.CLEAR);
    }

    private void prepareCanvasMode(Mode mode) {
        paint.reset();
        paint.setAntiAlias(true);
        if (mode == Mode.REPLACE) {
            clearMask();
            paint.setXfermode(null);
        } else if (mode == Mode.ADD) {
            paint.setXfermode(null); // Draws white overlay
        } else if (mode == Mode.SUBTRACT) {
            paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        }
    }

    private void updateVectorPath(Path newPath, Mode mode) {
        if (mode == Mode.REPLACE) {
            selectionPath.set(newPath);
        } else if (mode == Mode.ADD) {
            selectionPath.op(newPath, Path.Op.UNION);
        } else if (mode == Mode.SUBTRACT) {
            selectionPath.op(newPath, Path.Op.DIFFERENCE);
        }
    }

    private void boxBlur(byte[] src, byte[] dst, int w, int h, int radius) {
        // Fast 1D box blur implementation for ALPHA_8
        int[] temp = new int[Math.max(w, h)];
        
        // Horizontal pass
        for (int y = 0; y < h; y++) {
            int sum = 0;
            int hits = 0;
            int offset = y * w;
            for (int x = -radius; x < w + radius; x++) {
                int oldIndex = x - radius - 1;
                if (oldIndex >= 0 && oldIndex < w) {
                    sum -= (src[offset + oldIndex] & 0xFF);
                    hits--;
                }
                int newIndex = x + radius;
                if (newIndex >= 0 && newIndex < w) {
                    sum += (src[offset + newIndex] & 0xFF);
                    hits++;
                }
                if (x >= 0 && x < w) {
                    temp[x] = sum / Math.max(1, hits);
                }
            }
            for (int x = 0; x < w; x++) {
                dst[offset + x] = (byte) temp[x];
            }
        }
        
        // Vertical pass
        for (int x = 0; x < w; x++) {
            int sum = 0;
            int hits = 0;
            for (int y = -radius; y < h + radius; y++) {
                int oldIndex = y - radius - 1;
                if (oldIndex >= 0 && oldIndex < h) {
                    sum -= (dst[oldIndex * w + x] & 0xFF);
                    hits--;
                }
                int newIndex = y + radius;
                if (newIndex >= 0 && newIndex < h) {
                    sum += (dst[newIndex * w + x] & 0xFF);
                    hits++;
                }
                if (y >= 0 && y < h) {
                    temp[y] = sum / Math.max(1, hits);
                }
            }
            for (int y = 0; y < h; y++) {
                dst[y * w + x] = (byte) temp[y];
            }
        }
    }

    private void morphology(boolean dilate, int radius) {
        // Morphological dilation (expansion) or erosion (shrinkage)
        byte[] src = new byte[width * height];
        selectionMask.copyPixelsToBuffer(java.nio.ByteBuffer.wrap(src));
        byte[] dst = new byte[width * height];

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int target = dilate ? 0 : 255;
                for (int dy = -radius; dy <= radius; dy++) {
                    int ny = y + dy;
                    if (ny < 0 || ny >= height) continue;
                    for (int dx = -radius; dx <= radius; dx++) {
                        int nx = x + dx;
                        if (nx < 0 || nx >= width) continue;
                        
                        int val = src[ny * width + nx] & 0xFF;
                        if (dilate) {
                            if (val > target) target = val;
                        } else {
                            if (val < target) target = val;
                        }
                    }
                }
                dst[y * width + x] = (byte) target;
            }
        }
        selectionMask.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(dst));
    }
}

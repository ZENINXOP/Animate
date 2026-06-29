package com.animate.engine;

import android.graphics.Bitmap;
import android.graphics.Color;

public class NativeBrushEngine {
    private long nativeContext;
    private boolean released = false;

    public NativeBrushEngine() {
        nativeContext = NativeLib.nativeInitialize();
    }

    public long getNativeContext() {
        return nativeContext;
    }

    public boolean isReleased() {
        return released;
    }

    public boolean loadBrush(float size, float opacity, float flow, float hardness,
            float spacing, float scatter, float rotation, float angle,
            float randomSize, float randomOpacity, float wetness, boolean eraser) {
        return loadBrush(size, opacity, flow, hardness, spacing, scatter, rotation, angle,
                randomSize, randomOpacity, wetness, eraser, 0.0f, 1.0f, false, false, false);
    }

    public boolean loadBrush(float size, float opacity, float flow, float hardness,
            float spacing, float scatter, float rotation, float angle,
            float randomSize, float randomOpacity, float wetness, boolean eraser,
            float textureOpacity, float textureScale) {
        return loadBrush(size, opacity, flow, hardness, spacing, scatter, rotation, angle,
                randomSize, randomOpacity, wetness, eraser, textureOpacity, textureScale,
                false, false, false);
    }

    public boolean loadBrush(float size, float opacity, float flow, float hardness,
            float spacing, float scatter, float rotation, float angle,
            float randomSize, float randomOpacity, float wetness, boolean eraser,
            float textureOpacity, float textureScale,
            boolean isStamp, boolean followRotation) {
        return loadBrush(size, opacity, flow, hardness, spacing, scatter, rotation, angle,
                randomSize, randomOpacity, wetness, eraser, textureOpacity, textureScale,
                isStamp, followRotation, false);
    }

    public boolean loadBrush(float size, float opacity, float flow, float hardness,
            float spacing, float scatter, float rotation, float angle,
            float randomSize, float randomOpacity, float wetness, boolean eraser,
            float textureOpacity, float textureScale,
            boolean isStamp, boolean followRotation, boolean alphaLocked) {
        if (nativeContext == 0) return false;
        return NativeLib.nativeLoadBrush(nativeContext,
                size, opacity, flow, hardness, spacing,
                scatter, rotation, angle,
                randomSize, randomOpacity, wetness, eraser,
                textureOpacity, textureScale,
                isStamp, followRotation, alphaLocked);
    }

    public void setColor(float r, float g, float b) {
        if (nativeContext != 0) {
            NativeLib.nativeSetColor(nativeContext, r, g, b);
        }
    }

    public void setColor(int color) {
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = (color & 0xFF) / 255f;
        setColor(r, g, b);
    }

    public void setSymmetry(int type, float cx, float cy, int divisions) {
        if (nativeContext != 0) {
            NativeLib.nativeSetSymmetry(nativeContext, type, cx, cy, divisions);
        }
    }

    public boolean setBitmap(Bitmap bitmap) {
        if (nativeContext == 0 || bitmap == null) return false;
        return NativeLib.nativeSetBitmap(nativeContext, bitmap);
    }

    public void releaseBitmap(Bitmap bitmap) {
        if (nativeContext != 0 && bitmap != null) {
            NativeLib.nativeReleaseBitmap(nativeContext, bitmap);
        }
    }

    public boolean setTexture(Bitmap textureBitmap) {
        if (nativeContext == 0 || textureBitmap == null) return false;
        return NativeLib.nativeSetTexture(nativeContext, textureBitmap);
    }

    public void releaseTexture() {
        if (nativeContext != 0) {
            NativeLib.nativeReleaseTexture(nativeContext);
        }
    }

    public boolean setStamp(Bitmap stampBitmap) {
        if (nativeContext == 0 || stampBitmap == null) return false;
        return NativeLib.nativeSetStamp(nativeContext, stampBitmap);
    }

    public void releaseStamp() {
        if (nativeContext != 0) {
            NativeLib.nativeReleaseStamp(nativeContext);
        }
    }

    public boolean setSelectionMask(Bitmap maskBitmap) {
        if (nativeContext == 0) return false;
        if (maskBitmap == null) {
            NativeLib.nativeReleaseSelectionMask(nativeContext);
            return true;
        }
        return NativeLib.nativeSetSelectionMask(nativeContext, maskBitmap);
    }

    public void releaseSelectionMask() {
        if (nativeContext != 0) {
            NativeLib.nativeReleaseSelectionMask(nativeContext);
        }
    }

    public void beginStroke() {
        if (nativeContext != 0) {
            NativeLib.nativeBeginStroke(nativeContext);
        }
    }

    public void strokeTo(float x, float y, float pressure, float velocity) {
        if (nativeContext != 0) {
            NativeLib.nativeStrokeTo(nativeContext, x, y, pressure, velocity);
        }
    }

    public void endStroke() {
        if (nativeContext != 0) {
            NativeLib.nativeEndStroke(nativeContext);
        }
    }

    public boolean generatePreview(Bitmap bitmap, int color) {
        if (nativeContext == 0 || bitmap == null) return false;
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = (color & 0xFF) / 255f;
        return NativeLib.nativeGeneratePreview(nativeContext, bitmap, r, g, b);
    }

    public void release() {
        if (nativeContext != 0) {
            NativeLib.nativeRelease(nativeContext);
            nativeContext = 0;
            released = true;
        }
    }

    @Override
    protected void finalize() throws Throwable {
        release();
        super.finalize();
    }
}

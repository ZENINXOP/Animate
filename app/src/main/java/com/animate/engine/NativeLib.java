package com.animate.engine;

import android.graphics.Bitmap;

public class NativeLib {
    static {
        System.loadLibrary("animatenative");
    }

    public static native long nativeInitialize();

    public static native boolean nativeLoadBrush(long ctx,
            float size, float opacity, float flow, float hardness, float spacing,
            float scatter, float rotation, float angle,
            float randomSize, float randomOpacity, float wetness, boolean eraser,
            float textureOpacity, float textureScale,
            boolean isStamp, boolean followRotation, boolean alphaLocked);

    public static native void nativeSetColor(long ctx, float r, float g, float b);

    public static native void nativeSetSymmetry(long ctx, int type, float cx, float cy, int divisions);

    public static native boolean nativeSetBitmap(long ctx, Bitmap bitmap);

    public static native void nativeReleaseBitmap(long ctx, Bitmap bitmap);

    public static native boolean nativeSetTexture(long ctx, Bitmap bitmap);

    public static native void nativeReleaseTexture(long ctx);

    public static native boolean nativeSetStamp(long ctx, Bitmap bitmap);

    public static native void nativeReleaseStamp(long ctx);

    public static native void nativeBeginStroke(long ctx);

    public static native void nativeStrokeTo(long ctx, float x, float y,
            float pressure, float velocity);

    public static native void nativeEndStroke(long ctx);

    public static native boolean nativeGeneratePreview(long ctx, Bitmap bitmap,
            float r, float g, float b);

    public static native boolean nativeSetSelectionMask(long ctx, Bitmap maskBitmap);
    public static native void nativeReleaseSelectionMask(long ctx);

    public static native void nativeRelease(long ctx);
}

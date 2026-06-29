#include <jni.h>
#include <android/bitmap.h>
#include <android/log.h>
#include "../BrushEngine.h"

#define LOG_TAG "AniMateNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_animate_engine_NativeLib_nativeInitialize(JNIEnv* env, jclass clazz) {
    BrushEngine* engine = new BrushEngine();
    LOGI("BrushEngine initialized");
    return (jlong)(intptr_t)engine;
}

JNIEXPORT jboolean JNICALL
Java_com_animate_engine_NativeLib_nativeLoadBrush(JNIEnv* env, jclass clazz, jlong ctx,
        jfloat size, jfloat opacity, jfloat flow, jfloat hardness, jfloat spacing,
        jfloat scatter, jfloat rotation, jfloat angle,
        jfloat randomSize, jfloat randomOpacity, jfloat wetness, jboolean eraser,
        jfloat textureOpacity, jfloat textureScale,
        jboolean isStamp, jboolean followRotation, jboolean alphaLocked) {
    BrushEngine* engine = (BrushEngine*)(intptr_t)ctx;
    if (!engine) return JNI_FALSE;

    BrushParams params;
    params.size = size;
    params.opacity = opacity;
    params.flow = flow;
    params.hardness = hardness;
    params.spacing = spacing;
    params.scatter = scatter;
    params.rotation = rotation;
    params.angle = angle;
    params.randomSize = randomSize;
    params.randomOpacity = randomOpacity;
    params.wetness = wetness;
    params.eraser = (bool)eraser;
    params.textureOpacity = textureOpacity;
    params.textureScale = textureScale;
    params.isStamp = (bool)isStamp;
    params.followRotation = (bool)followRotation;
    params.alphaLocked = (bool)alphaLocked;

    engine->loadBrush(params);
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_animate_engine_NativeLib_nativeSetColor(JNIEnv* env, jclass clazz, jlong ctx,
        jfloat r, jfloat g, jfloat b) {
    BrushEngine* engine = (BrushEngine*)(intptr_t)ctx;
    if (engine) engine->setColor(r, g, b);
}

JNIEXPORT void JNICALL
Java_com_animate_engine_NativeLib_nativeSetSymmetry(JNIEnv* env, jclass clazz, jlong ctx,
        jint type, jfloat cx, jfloat cy, jint divisions) {
    BrushEngine* engine = (BrushEngine*)(intptr_t)ctx;
    if (engine) {
        engine->setSymmetry(type, cx, cy, divisions);
    }
}

JNIEXPORT jboolean JNICALL
Java_com_animate_engine_NativeLib_nativeSetBitmap(JNIEnv* env, jclass clazz, jlong ctx,
        jobject bitmap) {
    BrushEngine* engine = (BrushEngine*)(intptr_t)ctx;
    if (!engine || !bitmap) return JNI_FALSE;

    AndroidBitmapInfo info;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != 0) return JNI_FALSE;
    if (info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) return JNI_FALSE;

    void* pixels;
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) != 0) return JNI_FALSE;

    engine->setBitmap((uint8_t*)pixels, info.width, info.height, info.stride);
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_animate_engine_NativeLib_nativeReleaseBitmap(JNIEnv* env, jclass clazz, jlong ctx,
        jobject bitmap) {
    BrushEngine* engine = (BrushEngine*)(intptr_t)ctx;
    if (!engine) return;

    engine->releaseBitmap();
    if (bitmap) {
        AndroidBitmap_unlockPixels(env, bitmap);
    }
}

JNIEXPORT jboolean JNICALL
Java_com_animate_engine_NativeLib_nativeSetTexture(JNIEnv* env, jclass clazz, jlong ctx,
        jobject bitmap) {
    BrushEngine* engine = (BrushEngine*)(intptr_t)ctx;
    if (!engine || !bitmap) return JNI_FALSE;

    AndroidBitmapInfo info;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != 0) return JNI_FALSE;

    void* pixels;
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) != 0) return JNI_FALSE;

    uint8_t* rgbaPixels = (uint8_t*)pixels;
    int w = info.width;
    int h = info.height;
    int stride = info.stride;

    int graySize = w * h;
    uint8_t* grayData = new uint8_t[graySize];

    if (info.format == ANDROID_BITMAP_FORMAT_RGBA_8888) {
        for (int y = 0; y < h; y++) {
            uint32_t* row = (uint32_t*)(rgbaPixels + (size_t)y * stride);
            for (int x = 0; x < w; x++) {
                uint32_t px = row[x];
                uint8_t r = (px >> 16) & 0xFF;
                uint8_t g = (px >> 8) & 0xFF;
                uint8_t b = px & 0xFF;
                grayData[y * w + x] = (uint8_t)(r * 0.299f + g * 0.587f + b * 0.114f);
            }
        }
    } else {
        delete[] grayData;
        AndroidBitmap_unlockPixels(env, bitmap);
        return JNI_FALSE;
    }

    AndroidBitmap_unlockPixels(env, bitmap);

    bool result = engine->setTexture(grayData, w, h);
    delete[] grayData;
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_animate_engine_NativeLib_nativeReleaseTexture(JNIEnv* env, jclass clazz, jlong ctx) {
    BrushEngine* engine = (BrushEngine*)(intptr_t)ctx;
    if (engine) engine->releaseTexture();
}

JNIEXPORT jboolean JNICALL
Java_com_animate_engine_NativeLib_nativeSetStamp(JNIEnv* env, jclass clazz, jlong ctx,
        jobject bitmap) {
    BrushEngine* engine = (BrushEngine*)(intptr_t)ctx;
    if (!engine || !bitmap) return JNI_FALSE;

    AndroidBitmapInfo info;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != 0) return JNI_FALSE;
    if (info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) return JNI_FALSE;

    void* pixels;
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) != 0) return JNI_FALSE;

    int w = info.width;
    int h = info.height;
    int stride = info.stride;

    // Copy RGBA data (handle stride != w*4)
    int dataSize = w * h * 4;
    uint8_t* rgbaData = new uint8_t[dataSize];
    uint8_t* srcPixels = (uint8_t*)pixels;
    for (int y = 0; y < h; y++) {
        memcpy(rgbaData + y * w * 4, srcPixels + (size_t)y * stride, w * 4);
    }

    AndroidBitmap_unlockPixels(env, bitmap);

    bool result = engine->setStamp(rgbaData, w, h);
    delete[] rgbaData;
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_animate_engine_NativeLib_nativeReleaseStamp(JNIEnv* env, jclass clazz, jlong ctx) {
    BrushEngine* engine = (BrushEngine*)(intptr_t)ctx;
    if (engine) engine->releaseStamp();
}

JNIEXPORT void JNICALL
Java_com_animate_engine_NativeLib_nativeBeginStroke(JNIEnv* env, jclass clazz, jlong ctx) {
    BrushEngine* engine = (BrushEngine*)(intptr_t)ctx;
    if (engine) engine->beginStroke();
}

JNIEXPORT void JNICALL
Java_com_animate_engine_NativeLib_nativeStrokeTo(JNIEnv* env, jclass clazz, jlong ctx,
        jfloat x, jfloat y, jfloat pressure, jfloat velocity) {
    BrushEngine* engine = (BrushEngine*)(intptr_t)ctx;
    if (engine) engine->strokeTo(x, y, pressure, velocity);
}

JNIEXPORT void JNICALL
Java_com_animate_engine_NativeLib_nativeEndStroke(JNIEnv* env, jclass clazz, jlong ctx) {
    BrushEngine* engine = (BrushEngine*)(intptr_t)ctx;
    if (engine) engine->endStroke();
}

JNIEXPORT jboolean JNICALL
Java_com_animate_engine_NativeLib_nativeGeneratePreview(JNIEnv* env, jclass clazz, jlong ctx,
        jobject bitmap, jfloat r, jfloat g, jfloat b) {
    BrushEngine* engine = (BrushEngine*)(intptr_t)ctx;
    if (!engine || !bitmap) return JNI_FALSE;

    AndroidBitmapInfo info;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != 0) return JNI_FALSE;
    if (info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) return JNI_FALSE;

    void* pixels;
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) != 0) return JNI_FALSE;

    bool result = engine->generatePreview((uint8_t*)pixels, info.width, info.height,
                                           info.stride, r, g, b);

    AndroidBitmap_unlockPixels(env, bitmap);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_animate_engine_NativeLib_nativeRelease(JNIEnv* env, jclass clazz, jlong ctx) {
    BrushEngine* engine = (BrushEngine*)(intptr_t)ctx;
    if (engine) {
        delete engine;
        LOGI("BrushEngine released");
    }
}

JNIEXPORT jboolean JNICALL
Java_com_animate_engine_NativeLib_nativeSetSelectionMask(JNIEnv* env, jclass clazz, jlong ctx,
        jobject maskBmp) {
    BrushEngine* engine = (BrushEngine*)(intptr_t)ctx;
    if (!engine || !maskBmp) return JNI_FALSE;

    AndroidBitmapInfo info;
    if (AndroidBitmap_getInfo(env, maskBmp, &info) != 0) return JNI_FALSE;
    if (info.format != ANDROID_BITMAP_FORMAT_A_8) return JNI_FALSE;

    void* pixels;
    if (AndroidBitmap_lockPixels(env, maskBmp, &pixels) != 0) return JNI_FALSE;

    bool result = engine->setSelectionMask((uint8_t*)pixels, info.width, info.height);
    AndroidBitmap_unlockPixels(env, maskBmp);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_animate_engine_NativeLib_nativeReleaseSelectionMask(JNIEnv* env, jclass clazz, jlong ctx) {
    BrushEngine* engine = (BrushEngine*)(intptr_t)ctx;
    if (engine) engine->releaseSelectionMask();
}

}


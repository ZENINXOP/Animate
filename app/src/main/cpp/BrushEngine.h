#ifndef ANIMATE_BRUSH_ENGINE_H
#define ANIMATE_BRUSH_ENGINE_H

#include <cstdint>
#include <vector>
#include <cmath>
#include <algorithm>
#include <cstring>

struct BrushParams {
    float size = 25.0f;
    float opacity = 1.0f;
    float flow = 1.0f;
    float hardness = 0.9f;
    float spacing = 0.05f;
    float scatter = 0.0f;
    float rotation = 0.0f;
    float angle = 0.0f;
    float randomSize = 0.0f;
    float randomOpacity = 0.0f;
    float wetness = 0.0f;
    bool eraser = false;
    float textureOpacity = 0.0f;
    float textureScale = 1.0f;
    bool isStamp = false;
    bool followRotation = false;
    bool alphaLocked = false;
};

struct SymmetryParams {
    int type = 0; // 0: none, 1: horiz, 2: vert, 3: two_axis, 4: radial, 5: kaleidoscope
    float centerX = 500.0f;
    float centerY = 500.0f;
    int divisions = 6;
};

class BrushEngine {
public:
    BrushEngine();
    ~BrushEngine();

    void loadBrush(const BrushParams& params);
    void setColor(float r, float g, float b);
    void setSymmetry(int type, float cx, float cy, int div);

    bool setBitmap(uint8_t* pixels, int width, int height, int stride);
    void releaseBitmap();

    bool setTexture(const uint8_t* grayscaleData, int width, int height);
    void releaseTexture();

    bool setStamp(const uint8_t* rgbaData, int width, int height);
    void releaseStamp();

    bool setSelectionMask(const uint8_t* maskData, int width, int height);
    void releaseSelectionMask();

    void beginStroke();
    void strokeTo(float x, float y, float pressure, float velocity);
    void endStroke();

    bool generatePreview(uint8_t* pixels, int width, int height, int stride,
                         float r, float g, float b);

private:
    BrushParams params;
    float colorR, colorG, colorB;
    float premultipliedR, premultipliedG, premultipliedB;

    uint8_t* pixels;
    int bmpWidth, bmpHeight, bmpStride;
    bool bitmapLocked;

    uint8_t* texData;
    int texWidth, texHeight;
    bool hasTexture;

    // Stamp brush data (RGBA)
    uint8_t* stampData;
    int stampWidth, stampHeight;
    bool hasStamp;

    // Selection mask data (ALPHA_8)
    uint8_t* selectionMask;
    int selectWidth, selectHeight;
    bool hasSelection;

    bool stroking;
    float lastX, lastY;
    float distanceAccum;
    float prevAngle; // Track stroke direction for followRotation

    uint32_t rngState;

    struct TipEntry {
        int size;
        float hardness;
        std::vector<float> data;
    };
    std::vector<TipEntry> tipCache;

    static float fastPow(float base, float exp);
    const float* getTip(int size, float hardness);
    void renderDab(float x, float y, float dabSize, float dabOpacity);
    void renderStampDab(float x, float y, float dabSize, float dabOpacity, float angle);
public:
    struct SymPt {
        float x;
        float y;
        float angle;
    };
private:
    void renderSingleDab(float x, float y, float dabSize, float dabOpacity);
    void renderSingleStampDab(float x, float y, float dabSize, float dabOpacity, float angle);
    void computeSymmetryPoints(float x, float y, float baseAngle, std::vector<SymPt>& points);
    inline void plotPixel(int x, int y, float alpha);

    inline uint32_t xorshift32() {
        rngState ^= rngState << 13;
        rngState ^= rngState >> 17;
        rngState ^= rngState << 5;
        return rngState;
    }

    inline float fastRand() {
        return (float)(xorshift32() & 0x7FFFFFFF) / (float)0x7FFFFFFF;
    }

    SymmetryParams symmetry;
};

#endif

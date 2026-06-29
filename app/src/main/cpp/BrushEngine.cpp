#include "BrushEngine.h"

BrushEngine::BrushEngine()
    : colorR(0), colorG(0), colorB(0),
      premultipliedR(0), premultipliedG(0), premultipliedB(0),
      pixels(nullptr), bmpWidth(0), bmpHeight(0), bmpStride(0), bitmapLocked(false),
      texData(nullptr), texWidth(0), texHeight(0), hasTexture(false),
      stampData(nullptr), stampWidth(0), stampHeight(0), hasStamp(false),
      selectionMask(nullptr), selectWidth(0), selectHeight(0), hasSelection(false),
      stroking(false), lastX(0), lastY(0), distanceAccum(0), prevAngle(0),
      rngState(0x12345678) {}

BrushEngine::~BrushEngine() {
    releaseTexture();
    releaseStamp();
    releaseSelectionMask();
}

void BrushEngine::loadBrush(const BrushParams& p) {
    params = p;
    tipCache.clear();
}

void BrushEngine::setColor(float r, float g, float b) {
    colorR = r;
    colorG = g;
    colorB = b;
    premultipliedR = r;
    premultipliedG = g;
    premultipliedB = b;
}

void BrushEngine::setSymmetry(int type, float cx, float cy, int div) {
    symmetry.type = type;
    symmetry.centerX = cx;
    symmetry.centerY = cy;
    symmetry.divisions = div > 0 ? div : 6;
}

bool BrushEngine::setTexture(const uint8_t* grayscaleData, int w, int h) {
    releaseTexture();
    if (!grayscaleData || w <= 0 || h <= 0) return false;
    texData = new uint8_t[w * h];
    memcpy(texData, grayscaleData, w * h);
    texWidth = w;
    texHeight = h;
    hasTexture = true;
    return true;
}

void BrushEngine::releaseTexture() {
    if (texData) {
        delete[] texData;
        texData = nullptr;
    }
    texWidth = 0;
    texHeight = 0;
    hasTexture = false;
}

bool BrushEngine::setStamp(const uint8_t* rgbaData, int w, int h) {
    releaseStamp();
    if (!rgbaData || w <= 0 || h <= 0) return false;
    int dataSize = w * h * 4; // RGBA
    stampData = new uint8_t[dataSize];
    memcpy(stampData, rgbaData, dataSize);
    stampWidth = w;
    stampHeight = h;
    hasStamp = true;
    return true;
}

void BrushEngine::releaseStamp() {
    if (stampData) {
        delete[] stampData;
        stampData = nullptr;
    }
    stampWidth = 0;
    stampHeight = 0;
    hasStamp = false;
}

bool BrushEngine::setSelectionMask(const uint8_t* maskData, int w, int h) {
    releaseSelectionMask();
    if (!maskData || w <= 0 || h <= 0) return false;
    selectWidth = w;
    selectHeight = h;
    int size = w * h;
    selectionMask = new uint8_t[size];
    memcpy(selectionMask, maskData, size);
    hasSelection = true;
    return true;
}

void BrushEngine::releaseSelectionMask() {
    if (selectionMask) {
        delete[] selectionMask;
        selectionMask = nullptr;
    }
    selectWidth = 0;
    selectHeight = 0;
    hasSelection = false;
}

bool BrushEngine::setBitmap(uint8_t* px, int w, int h, int s) {
    pixels = px;
    bmpWidth = w;
    bmpHeight = h;
    bmpStride = s;
    bitmapLocked = true;
    return true;
}

void BrushEngine::releaseBitmap() {
    pixels = nullptr;
    bitmapLocked = false;
}

void BrushEngine::beginStroke() {
    stroking = true;
    distanceAccum = 0;
    lastX = -1;
    lastY = -1;
    prevAngle = 0;
    rngState = 0x12345678;
}

void BrushEngine::strokeTo(float x, float y, float pressure, float velocity) {
    if (!bitmapLocked || !stroking) return;
    if (pressure <= 0) pressure = 1.0f;

    float effectiveSize = params.size * pressure;
    float effectiveOpacity = params.opacity * params.flow * pressure;
    float spacingDist = effectiveSize * std::max(0.02f, params.spacing);

    if (lastX < 0) {
        if (hasStamp && params.isStamp) {
            renderStampDab(x, y, effectiveSize, effectiveOpacity, prevAngle);
        } else {
            renderDab(x, y, effectiveSize, effectiveOpacity);
        }
        lastX = x;
        lastY = y;
        return;
    }

    float dx = x - lastX;
    float dy = y - lastY;
    float segmentLen = dx * dx + dy * dy;

    if (segmentLen < 0.01f) return;

    segmentLen = std::sqrt(segmentLen);
    float invSegLen = 1.0f / segmentLen;
    float stepX = dx * invSegLen;
    float stepY = dy * invSegLen;
    float currentDist = distanceAccum;

    // Calculate stroke angle for followRotation stamps
    float strokeAngle = std::atan2(dy, dx);
    // Smooth angle transition to avoid jitter
    float angleDiff = strokeAngle - prevAngle;
    while (angleDiff > 3.14159f) angleDiff -= 6.28318f;
    while (angleDiff < -3.14159f) angleDiff += 6.28318f;
    prevAngle = prevAngle + angleDiff * 0.4f;

    bool doRandom = params.randomSize > 0 || params.randomOpacity > 0;
    bool doScatter = params.scatter > 0;
    float scatterAmount = effectiveSize * params.scatter;
    bool useStamp = hasStamp && params.isStamp;

    while (currentDist < segmentLen) {
        float px = lastX + stepX * currentDist;
        float py = lastY + stepY * currentDist;

        float sz = effectiveSize;
        float op = effectiveOpacity;

        if (doRandom) {
            if (params.randomSize > 0) {
                float rv = fastRand();
                sz *= 1.0f + params.randomSize * (rv * 2.0f - 1.0f);
            }
            if (params.randomOpacity > 0) {
                float rv = fastRand();
                op *= 1.0f + params.randomOpacity * (rv * 2.0f - 1.0f);
            }
        }

        if (doScatter) {
            px += (fastRand() - 0.5f) * scatterAmount;
            py += (fastRand() - 0.5f) * scatterAmount;
        }

        if (useStamp) {
            float angle = params.followRotation ? prevAngle : params.angle;
            renderStampDab(px, py, sz, op, angle);
        } else {
            renderDab(px, py, sz, op);
        }
        currentDist += spacingDist;
    }

    distanceAccum = currentDist - segmentLen;
    lastX = x;
    lastY = y;
}

void BrushEngine::endStroke() {
    stroking = false;
}

float BrushEngine::fastPow(float base, float exp) {
    if (exp <= 0.0f) return 1.0f;
    if (exp >= 10.0f) return 0.0f;
    if (base <= 0.0f) return 0.0f;
    union { float f; int i; } u;
    u.f = base;
    u.i = (int)(exp * (u.i - 0x3f800000) + 0x3f800000);
    return u.f;
}

const float* BrushEngine::getTip(int size, float hardness) {
    if (size < 2) size = 2;

    for (auto& entry : tipCache) {
        if (entry.size == size && std::abs(entry.hardness - hardness) < 0.01f) {
            return entry.data.data();
        }
    }

    TipEntry entry;
    entry.size = size;
    entry.hardness = hardness;
    entry.data.resize(size * size);

    float radius = size / 2.0f;
    float cx = radius;
    float cy = radius;
    float exp = hardness * 8.0f + 1.0f;
    float invRadius = 1.0f / radius;

    for (int y = 0; y < size; y++) {
        float dy = (y + 0.5f) - cy;
        float dy2 = dy * dy;
        for (int x = 0; x < size; x++) {
            float dx = (x + 0.5f) - cx;
            float dist = std::sqrt(dx * dx + dy2) * invRadius;
            if (dist >= 1.0f) {
                entry.data[y * size + x] = 0.0f;
            } else {
                entry.data[y * size + x] = fastPow(1.0f - dist, exp);
            }
        }
    }

    tipCache.push_back(std::move(entry));
    if (tipCache.size() > 32) {
        tipCache.erase(tipCache.begin());
    }

    return tipCache.back().data.data();
}

void BrushEngine::computeSymmetryPoints(float x, float y, float baseAngle, std::vector<SymPt>& points) {
    points.push_back({x, y, baseAngle});

    float cx = symmetry.centerX;
    float cy = symmetry.centerY;

    if (symmetry.type == 1) { // Horizontal reflection
        points.push_back({x, cy - (y - cy), -baseAngle});
    } else if (symmetry.type == 2) { // Vertical reflection
        points.push_back({cx - (x - cx), y, (float)(M_PI - baseAngle)});
    } else if (symmetry.type == 3) { // Two Axis reflection
        points.push_back({cx - (x - cx), y, (float)(M_PI - baseAngle)});
        points.push_back({x, cy - (y - cy), -baseAngle});
        points.push_back({cx - (x - cx), cy - (y - cy), (float)(M_PI + baseAngle)});
    } else if (symmetry.type == 4) { // Radial
        float dx = x - cx;
        float dy = y - cy;
        float r = std::hypot(dx, dy);
        float basePosAngle = std::atan2(dy, dx);
        for (int i = 1; i < symmetry.divisions; i++) {
            double angleOffset = 2.0 * M_PI * i / symmetry.divisions;
            double angle = basePosAngle + angleOffset;
            points.push_back({cx + (float)(r * std::cos(angle)), cy + (float)(r * std::sin(angle)), (float)(baseAngle + angleOffset)});
        }
    } else if (symmetry.type == 5) { // Kaleidoscope
        float dx = x - cx;
        float dy = y - cy;
        float r = std::hypot(dx, dy);
        float basePosAngle = std::atan2(dy, dx);
        int div = symmetry.divisions;
        for (int i = 0; i < div; i++) {
            double angleOffset = 2.0 * M_PI * i / div;
            double angle = basePosAngle + angleOffset;
            if (i > 0) {
                points.push_back({cx + (float)(r * std::cos(angle)), cy + (float)(r * std::sin(angle)), (float)(baseAngle + angleOffset)});
            }
            // Reflected angle within the sector
            double refAngle = -basePosAngle + angleOffset;
            points.push_back({cx + (float)(r * std::cos(refAngle)), cy + (float)(r * std::sin(refAngle)), (float)(-baseAngle + angleOffset)});
        }
    }
}

void BrushEngine::renderDab(float x, float y, float dabSize, float dabOpacity) {
    if (!pixels || dabOpacity <= 0) return;
    if (symmetry.type == 0) {
        renderSingleDab(x, y, dabSize, dabOpacity);
        return;
    }
    std::vector<SymPt> points;
    computeSymmetryPoints(x, y, 0.0f, points);
    for (const auto& pt : points) {
        renderSingleDab(pt.x, pt.y, dabSize, dabOpacity);
    }
}

void BrushEngine::renderSingleDab(float x, float y, float dabSize, float dabOpacity) {
    if (!pixels || dabOpacity <= 0) return;

    int tipSize = std::max(2, (int)std::ceil(dabSize));
    float radius = dabSize * 0.5f;

    int floorStartX = (int)std::floor(x - radius);
    int floorStartY = (int)std::floor(y - radius);

    int startX = floorStartX;
    int startY = floorStartY;
    int endX = startX + tipSize;
    int endY = startY + tipSize;

    if (startX >= bmpWidth || startY >= bmpHeight || endX <= 0 || endY <= 0) return;

    if (startX < 0) startX = 0;
    if (startY < 0) startY = 0;
    if (endX > bmpWidth) endX = bmpWidth;
    if (endY > bmpHeight) endY = bmpHeight;

    const float* tip = getTip(tipSize, params.hardness);

    float srcR = premultipliedR;
    float srcG = premultipliedG;
    float srcB = premultipliedB;

    if (params.wetness > 0) {
        dabOpacity *= (1.0f - params.wetness * 0.3f);
    }

    float texScaleX = texWidth > 0 ? (float)texWidth / dabSize : 0;
    float texScaleY = texHeight > 0 ? (float)texHeight / dabSize : 0;
    bool texModulate = hasTexture && params.textureOpacity > 0;
    float texOp = params.textureOpacity;
    float invTexOp = 1.0f - texOp;

    for (int py = startY; py < endY; py++) {
        int tipRow = py - floorStartY;
        if (tipRow < 0 || tipRow >= tipSize) continue;

        uint32_t* row = (uint32_t*)(pixels + (size_t)py * bmpStride);

        for (int px = startX; px < endX; px++) {
            int tipCol = px - floorStartX;
            if (tipCol < 0 || tipCol >= tipSize) continue;

            float tipAlpha = tip[tipRow * tipSize + tipCol];
            if (tipAlpha <= 0.001f) continue;

            if (texModulate) {
                int tx = (int)(tipCol * texScaleX) % texWidth;
                int ty = (int)(tipRow * texScaleY) % texHeight;
                float texAlpha = texData[ty * texWidth + tx] / 255.0f;
                tipAlpha = tipAlpha * (texOp * texAlpha + invTexOp);
            }

            float maskAlpha = 1.0f;
            if (hasSelection && selectionMask && px >= 0 && px < selectWidth && py >= 0 && py < selectHeight) {
                maskAlpha = selectionMask[py * selectWidth + px] / 255.0f;
            }
            float alpha = tipAlpha * dabOpacity * maskAlpha;
            if (alpha <= 0.001f) continue;

            uint32_t dstPixel = row[px];
            float dstR = (dstPixel & 0xFF) / 255.0f;
            float dstG = ((dstPixel >> 8) & 0xFF) / 255.0f;
            float dstB = ((dstPixel >> 16) & 0xFF) / 255.0f;
            float dstA = ((dstPixel >> 24) & 0xFF) / 255.0f;

            if (params.eraser) {
                if (params.alphaLocked) continue;
                float newA = dstA * (1.0f - alpha);
                uint8_t r = (uint8_t)(dstR * newA * 255.0f);
                uint8_t g = (uint8_t)(dstG * newA * 255.0f);
                uint8_t b = (uint8_t)(dstB * newA * 255.0f);
                uint8_t a = (uint8_t)(newA * 255.0f);
                row[px] = ((uint32_t)a << 24) | ((uint32_t)b << 16) | ((uint32_t)g << 8) | r;
            } else {
                if (params.alphaLocked && dstA <= 0.001f) continue;
                float invAlpha = 1.0f - alpha;
                uint8_t r = (uint8_t)(std::min(1.0f, srcR * alpha + dstR * invAlpha) * 255.0f);
                uint8_t g = (uint8_t)(std::min(1.0f, srcG * alpha + dstG * invAlpha) * 255.0f);
                uint8_t b = (uint8_t)(std::min(1.0f, srcB * alpha + dstB * invAlpha) * 255.0f);
                uint8_t a = params.alphaLocked ? (uint8_t)(dstA * 255.0f) : (uint8_t)(std::min(1.0f, alpha + dstA * invAlpha) * 255.0f);
                row[px] = ((uint32_t)a << 24) | ((uint32_t)b << 16) | ((uint32_t)g << 8) | r;
            }
        }
    }
}

void BrushEngine::renderStampDab(float x, float y, float dabSize, float dabOpacity, float angle) {
    if (!pixels || !stampData || dabOpacity <= 0 || dabSize <= 0) return;
    if (symmetry.type == 0) {
        renderSingleStampDab(x, y, dabSize, dabOpacity, angle);
        return;
    }
    std::vector<SymPt> points;
    computeSymmetryPoints(x, y, angle, points);
    for (const auto& pt : points) {
        renderSingleStampDab(pt.x, pt.y, dabSize, dabOpacity, pt.angle);
    }
}

void BrushEngine::renderSingleStampDab(float x, float y, float dabSize, float dabOpacity, float angle) {
    if (!pixels || !stampData || dabOpacity <= 0 || dabSize <= 0) return;

    float halfSize = dabSize * 0.5f;
    float scale = dabSize / (float)stampWidth;

    float cosA = std::cos(angle);
    float sinA = std::sin(angle);

    // Bounding box of the rotated stamp
    float corners[4][2] = {
        {-halfSize, -halfSize}, {halfSize, -halfSize},
        {-halfSize, halfSize}, {halfSize, halfSize}
    };
    float minBX = 1e9f, minBY = 1e9f, maxBX = -1e9f, maxBY = -1e9f;
    for (auto& c : corners) {
        float rx = c[0] * cosA - c[1] * sinA + x;
        float ry = c[0] * sinA + c[1] * cosA + y;
        minBX = std::min(minBX, rx);
        minBY = std::min(minBY, ry);
        maxBX = std::max(maxBX, rx);
        maxBY = std::max(maxBY, ry);
    }

    int startX = std::max(0, (int)std::floor(minBX));
    int startY = std::max(0, (int)std::floor(minBY));
    int endX = std::min(bmpWidth, (int)std::ceil(maxBX));
    int endY = std::min(bmpHeight, (int)std::ceil(maxBY));

    if (startX >= endX || startY >= endY) return;

    float invScale = 1.0f / scale;

    for (int py = startY; py < endY; py++) {
        uint32_t* row = (uint32_t*)(pixels + (size_t)py * bmpStride);
        for (int px = startX; px < endX; px++) {
            // Map canvas pixel back to stamp space (inverse rotation + translation)
            float dx = (float)px - x;
            float dy = (float)py - y;
            float stampX = (dx * cosA + dy * sinA) * invScale + stampWidth * 0.5f;
            float stampY = (-dx * sinA + dy * cosA) * invScale + stampHeight * 0.5f;

            int sx = (int)stampX;
            int sy = (int)stampY;

            if (sx < 0 || sx >= stampWidth || sy < 0 || sy >= stampHeight) continue;

            int stampIdx = (sy * stampWidth + sx) * 4;
            uint8_t sR = stampData[stampIdx];
            uint8_t sG = stampData[stampIdx + 1];
            uint8_t sB = stampData[stampIdx + 2];
            uint8_t sA = stampData[stampIdx + 3];

            if (sA == 0) continue;

            // Apply brush color: use stamp alpha as mask, brush color as fill
            float stampAlpha = (sA / 255.0f) * dabOpacity;
            if (stampAlpha > 1.0f) stampAlpha = 1.0f;

            // Use brush color (premultiplied RGB) masked by stamp alpha
            float srcR = premultipliedR;
            float srcG = premultipliedG;
            float srcB = premultipliedB;

            // If the stamp has non-white/non-black color, blend stamp color with brush color
            // For monochrome stamps (our procedural ones), just use brush color + stamp alpha
            float stampLum = (sR * 0.299f + sG * 0.587f + sB * 0.114f) / 255.0f;
            float maskAlpha = 1.0f;
            if (hasSelection && selectionMask && px >= 0 && px < selectWidth && py >= 0 && py < selectHeight) {
                maskAlpha = selectionMask[py * selectWidth + px] / 255.0f;
            }
            float alpha = stampAlpha * stampLum * maskAlpha;

            if (alpha <= 0.001f) continue;

            uint32_t dstPixel = row[px];
            float dstR = (dstPixel & 0xFF) / 255.0f;
            float dstG = ((dstPixel >> 8) & 0xFF) / 255.0f;
            float dstB = ((dstPixel >> 16) & 0xFF) / 255.0f;
            float dstA = ((dstPixel >> 24) & 0xFF) / 255.0f;

            if (params.eraser) {
                if (params.alphaLocked) continue;
                float newA = dstA * (1.0f - alpha);
                uint8_t r = (uint8_t)(dstR * newA * 255.0f);
                uint8_t g = (uint8_t)(dstG * newA * 255.0f);
                uint8_t b = (uint8_t)(dstB * newA * 255.0f);
                uint8_t a = (uint8_t)(newA * 255.0f);
                row[px] = ((uint32_t)a << 24) | ((uint32_t)b << 16) | ((uint32_t)g << 8) | r;
            } else {
                if (params.alphaLocked && dstA <= 0.001f) continue;
                float invAlpha = 1.0f - alpha;
                uint8_t r = (uint8_t)(std::min(1.0f, srcR * alpha + dstR * invAlpha) * 255.0f);
                uint8_t g = (uint8_t)(std::min(1.0f, srcG * alpha + dstG * invAlpha) * 255.0f);
                uint8_t b = (uint8_t)(std::min(1.0f, srcB * alpha + dstB * invAlpha) * 255.0f);
                uint8_t a = params.alphaLocked ? (uint8_t)(dstA * 255.0f) : (uint8_t)(std::min(1.0f, alpha + dstA * invAlpha) * 255.0f);
                row[px] = ((uint32_t)a << 24) | ((uint32_t)b << 16) | ((uint32_t)g << 8) | r;
            }
        }
    }
}

void BrushEngine::plotPixel(int x, int y, float alpha) {
    if (x < 0 || x >= bmpWidth || y < 0 || y >= bmpHeight) return;
    uint32_t* row = (uint32_t*)(pixels + (size_t)y * bmpStride);
    uint32_t dst = row[x];
    float dstA = ((dst >> 24) & 0xFF) / 255.0f;
    float dstR = (dst & 0xFF) / 255.0f;
    float dstG = ((dst >> 8) & 0xFF) / 255.0f;
    float dstB = ((dst >> 16) & 0xFF) / 255.0f;

    float maskAlpha = 1.0f;
    if (hasSelection && selectionMask && x >= 0 && x < selectWidth && y >= 0 && y < selectHeight) {
        maskAlpha = selectionMask[y * selectWidth + x] / 255.0f;
    }
    float finalAlpha = alpha * maskAlpha;
    if (finalAlpha <= 0.001f) return;
    if (params.alphaLocked && dstA <= 0.001f) return;

    float invA = 1.0f - finalAlpha;
    uint8_t r = (uint8_t)((colorR * finalAlpha + dstR * invA) * 255.0f);
    uint8_t g = (uint8_t)((colorG * finalAlpha + dstG * invA) * 255.0f);
    uint8_t b = (uint8_t)((colorB * finalAlpha + dstB * invA) * 255.0f);
    uint8_t a = params.alphaLocked ? (uint8_t)(dstA * 255.0f) : (uint8_t)((finalAlpha + dstA * invA) * 255.0f);
    row[x] = ((uint32_t)a << 24) | ((uint32_t)b << 16) | ((uint32_t)g << 8) | r;
}

bool BrushEngine::generatePreview(uint8_t* px, int w, int h, int stride,
                                   float r, float g, float b) {
    uint8_t* oldPixels = pixels;
    int oldW = bmpWidth, oldH = bmpHeight, oldS = bmpStride;
    bool oldLocked = bitmapLocked;

    pixels = px;
    bmpWidth = w;
    bmpHeight = h;
    bmpStride = stride;
    bitmapLocked = true;

    BrushParams oldParams = params;
    setColor(r, g, b);

    float pw = (float)w;
    float ph = (float)h;

    if (params.eraser) {
        for (int y = 0; y < h; y++) {
            uint32_t* row = (uint32_t*)(pixels + (size_t)y * stride);
            for (int x = 0; x < w; x++) {
                uint8_t cr = (uint8_t)(r * 255.0f * 0.35f);
                uint8_t cg = (uint8_t)(g * 255.0f * 0.35f);
                uint8_t cb = (uint8_t)(b * 255.0f * 0.35f);
                row[x] = 0xFF000000 | ((uint32_t)cb << 16) | ((uint32_t)cg << 8) | cr;
            }
        }
    }

    // Build preview params that preserve the brush's character.
    // Brush sizes are authored for a ~1500px canvas. Scale them to the small
    // preview bitmap height (maxDim) with a reference size of 150.0f so details are visible.
    BrushParams previewParams = params;
    float maxDim = std::min(pw, ph);
    float referenceCanvas = 150.0f;
    float scaleFactor = maxDim / referenceCanvas;

    // Scale size proportionally, with a reasonable floor and ceiling
    float scaledSize = params.size * scaleFactor;
    float minSize = 2.5f;                    // don't go invisible
    float maxSize = maxDim * 0.65f;           // show brush width clearly
    if (scaledSize < minSize) scaledSize = minSize;
    if (scaledSize > maxSize) scaledSize = maxSize;
    previewParams.size = scaledSize;

    // Preserve scatter (reduced to 40% to keep dabs in-frame)
    previewParams.scatter = params.scatter * 0.4f;
    // Keep randomSize and randomOpacity — they define the brush's character
    previewParams.randomSize = params.randomSize;
    previewParams.randomOpacity = params.randomOpacity;
    // Scale spacing: preserve the ratio but ensure minimum coverage
    previewParams.spacing = std::max(0.02f, params.spacing);

    loadBrush(previewParams);

    float marginX = pw * 0.08f;
    float midY = ph * 0.5f;
    float amplitude = ph * 0.12f + scaledSize * 0.3f;
    if (amplitude > ph * 0.3f) amplitude = ph * 0.3f;

    beginStroke();
    int segs = 120;
    for (int i = 0; i <= segs; i++) {
        float t = (float)i / segs;
        float x = marginX + t * (pw - 2.0f * marginX);

        float y = midY + std::sin(t * 3.14159f) * amplitude
                       - std::sin(t * 2.0f * 3.14159f) * amplitude * 0.25f;

        float pressure;
        if (t < 0.12f) {
            float p = t / 0.12f;
            pressure = 0.05f + p * p * 0.95f;
        } else if (t > 0.88f) {
            float p = (1.0f - t) / 0.12f;
            pressure = 0.05f + p * p * 0.95f;
        } else {
            pressure = 1.0f;
        }

        float velocity = 0.8f + std::sin(t * 3.14159f) * 0.4f;
        strokeTo(x, y, pressure, velocity);
    }
    endStroke();

    pixels = oldPixels;
    bmpWidth = oldW;
    bmpHeight = oldH;
    bmpStride = oldS;
    bitmapLocked = oldLocked;

    loadBrush(oldParams);
    return true;
}

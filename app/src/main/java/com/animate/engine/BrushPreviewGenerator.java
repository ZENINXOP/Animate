package com.animate.engine;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import android.util.LruCache;

import com.animate.model.BrushInfo;

import java.io.InputStream;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BrushPreviewGenerator {
    private static final int PREVIEW_CACHE_SIZE_BYTES = 16 * 1024 * 1024;
    private static final ThreadLocal<NativeBrushEngine> threadEngine =
            ThreadLocal.withInitial(NativeBrushEngine::new);

    private final Context context;
    private final LruCache<String, Bitmap> previewCache;
    private final ExecutorService executor;
    private final AssetManager assetManager;
    private final ConcurrentHashMap<String, CompletableFuture<Bitmap>> inFlightPreviews =
            new ConcurrentHashMap<>();

    public BrushPreviewGenerator(Context context) {
        this.context = context.getApplicationContext();
        this.assetManager = this.context.getAssets();
        this.previewCache = new LruCache<String, Bitmap>(PREVIEW_CACHE_SIZE_BYTES) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount();
            }
        };
        this.executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(() -> {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                runnable.run();
            }, "BrushPreviewWorker");
            return thread;
        });
    }

    private Bitmap loadTextureBitmap(String texturePath) {
        try {
            InputStream is = assetManager.open("textures/" + texturePath);
            Bitmap bmp = BitmapFactory.decodeStream(is);
            is.close();
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    public Bitmap generatePreview(BrushInfo brushInfo, int width, int height) {
        NativeBrushEngine engine = threadEngine.get();
        try {
            if (engine.getNativeContext() == 0) {
                return createFallbackPreview(brushInfo, width, height);
            }

            boolean isStamp = brushInfo.isStampBrush();
            engine.loadBrush(
                brushInfo.getSize(), brushInfo.getOpacity(), brushInfo.getFlow(),
                brushInfo.getHardness(), brushInfo.getSpacing(), brushInfo.getScatter(),
                brushInfo.getRotation(), brushInfo.getAngle(),
                brushInfo.getRandomSize(), brushInfo.getRandomOpacity(),
                brushInfo.getWetness(), brushInfo.isEraser(),
                brushInfo.getTextureOpacity(), brushInfo.getTextureScale(),
                isStamp, brushInfo.isFollowRotation()
            );

            if (isStamp) {
                Bitmap stampBmp = com.animate.engine.StampGenerator.generateStamp(brushInfo.getStamp(), 128);
                if (stampBmp != null) {
                    engine.setStamp(stampBmp);
                }
            } else {
                engine.releaseStamp();
            }

            if (brushInfo.getTexture() != null && !brushInfo.getTexture().isEmpty()) {
                Bitmap texBmp = loadTextureBitmap(brushInfo.getTexture());
                if (texBmp != null) {
                    engine.setTexture(texBmp);
                    texBmp.recycle();
                }
            } else {
                engine.releaseTexture();
            }

            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            bitmap.eraseColor(Color.TRANSPARENT);

            boolean ok = engine.generatePreview(bitmap, Color.WHITE);
            
            // Clean up resources loaded into native context
            engine.releaseStamp();
            engine.releaseTexture();

            if (!ok) {
                bitmap.recycle();
                return createFallbackPreview(brushInfo, width, height);
            }
            return bitmap;
        } catch (Exception e) {
            e.printStackTrace();
            return createFallbackPreview(brushInfo, width, height);
        }
    }

    public Bitmap getFromCache(BrushInfo brushInfo, int width, int height) {
        String key = brushInfo.getId() + "_" + width + "x" + height;
        Bitmap cached = previewCache.get(key);
        if (cached != null && cached.isRecycled()) {
            previewCache.remove(key);
            return null;
        }
        return cached;
    }

    public Bitmap getPreview(BrushInfo brushInfo, int width, int height) {
        String key = brushInfo.getId() + "_" + width + "x" + height;
        Bitmap cached = previewCache.get(key);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }
        Bitmap preview = generatePreview(brushInfo, width, height);
        if (preview != null) {
            previewCache.put(key, preview);
        }
        return preview;
    }

    public void invalidate(BrushInfo brushInfo) {
        previewCache.evictAll();
    }

    public void clearCache() {
        previewCache.evictAll();
    }

    public void generatePreviewAsync(BrushInfo brushInfo, int width, int height, PreviewCallback callback) {
        Bitmap cached = getFromCache(brushInfo, width, height);
        if (cached != null) {
            callback.onPreviewReady(brushInfo, cached);
            return;
        }

        String key = brushInfo.getId() + "_" + width + "x" + height;
        CompletableFuture<Bitmap> newTask = new CompletableFuture<>();
        CompletableFuture<Bitmap> task = inFlightPreviews.putIfAbsent(key, newTask);

        if (task == null) {
            task = newTask;
            executor.execute(() -> {
                Bitmap preview = null;
                try {
                    preview = generatePreview(brushInfo, width, height);
                    if (preview != null) {
                        previewCache.put(key, preview);
                    }
                } finally {
                    newTask.complete(preview);
                    inFlightPreviews.remove(key, newTask);
                }
            });
        }

        task.thenAccept(preview -> callback.onPreviewReady(brushInfo, preview));
    }

    private Bitmap createFallbackPreview(BrushInfo brushInfo, int width, int height) {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint();
        paint.setAntiAlias(true);
        paint.setColor(Color.WHITE);
        paint.setStyle(Paint.Style.FILL);

        float midY = height / 2f;
        float amplitude = height * 0.2f;
        float startX = width * 0.1f;
        float endX = width * 0.9f;
        float maxStrokeWidth = Math.min(width, height) * 0.15f;

        // Draw a series of circles along an S-curve with variable size for pressure
        int segments = 80;
        for (int i = 0; i <= segments; i++) {
            float t = (float) i / segments;
            float x = startX + t * (endX - startX);
            float y = midY + (float) Math.sin(t * Math.PI) * amplitude
                           - (float) Math.sin(t * 2.0 * Math.PI) * amplitude * 0.3f;

            // Pressure simulation: fade in, hold, fade out
            float pressure;
            if (t < 0.15f) {
                pressure = 0.1f + (t / 0.15f) * 0.9f;
            } else if (t > 0.85f) {
                pressure = 0.1f + ((1.0f - t) / 0.15f) * 0.9f;
            } else {
                pressure = 1.0f;
            }

            float radius = maxStrokeWidth * pressure * 0.5f;
            paint.setAlpha((int)(200 * pressure + 55));
            canvas.drawCircle(x, y, Math.max(1f, radius), paint);
        }

        return bitmap;
    }

    public interface PreviewCallback {
        void onPreviewReady(BrushInfo brush, Bitmap preview);
    }
}

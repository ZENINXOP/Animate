package com.animate.model;

import android.content.Context;
import android.graphics.DashPathEffect;
import android.graphics.Paint;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceManager;

import java.util.Objects;

public class DrawAppearance {
    public EFFECTS effect = EFFECTS.none;
    public int stroke;
    public int fill;
    public int strokeSize = 5;
    // If this is set to true, stroke size is measured in dp instead of px
    public boolean useDP = false;

    // Constructor with just stroke/fill (integer colors)
    public DrawAppearance(int stroke, int fill) {
        this.stroke = stroke;
        this.fill = fill;
    }

    // Constructor with every option
    public DrawAppearance(int stroke, int fill, int strokeSize) {
        this.strokeSize = strokeSize;
        this.stroke = stroke;
        this.fill = fill;
    }

    /*
     * Sets DrawAppearance properties from application settings
     * @param context You need to pass a context e.g. MainActivity instance
     */
    public void loadFromSettings(Context context) {
        this.stroke = PreferenceManager.getDefaultSharedPreferences(context).getInt("strokeColor", -1);
        this.fill = PreferenceManager.getDefaultSharedPreferences(context).getInt("fillColor", -1);
        this.strokeSize = (int) Float.parseFloat(PreferenceManager.getDefaultSharedPreferences(context).getString("strokeSize", "5"));
    }

    /*
     * Initialises a <code>Paint</code> with a default configuration.
     * @param paint The <code>Paint</code> to initialise.
     */
    public void initialisePaint(Paint paint, float dpCorrection) {
        paint.setAntiAlias(true);
        paint.setStrokeWidth(!useDP ? strokeSize : strokeSize * dpCorrection);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeCap(Paint.Cap.ROUND);
        if (Objects.requireNonNull(effect) == EFFECTS.dashed) {
            paint.setPathEffect(new DashPathEffect(new float[]{
                    !useDP ? 5 : 5 * dpCorrection,
                    !useDP ? 15 : 15 * dpCorrection
            }, 0));
        }
    }

    /*
     * Creates a new DrawAppearance instance with the same values as the current one.
     * @return The copied DrawAppearance.
     */
    @NonNull
    @Override
    public DrawAppearance clone() {
        return new DrawAppearance(stroke, fill, strokeSize);
    }

    // Basic implementation of special FX
    public enum EFFECTS {none, dashed}
}

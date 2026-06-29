package com.animate;

import android.app.Application;

import com.animate.engine.BrushManager;
import com.google.android.material.color.DynamicColors;

public class FreePaintApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        DynamicColors.applyToActivitiesIfAvailable(this);

        Thread brushWarmup = new Thread(
                () -> BrushManager.getInstance(getApplicationContext()),
                "BrushLibraryWarmup");
        brushWarmup.start();
    }
}

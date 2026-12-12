package org.od9.dsp;

import android.app.Application;

public class DspApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Engine.get(this);
    }
}

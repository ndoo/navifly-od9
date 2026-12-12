package org.od9.dsp;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

/** Keeps the process, and with it the effect handle, alive when the app is not a persistent system app. */
public class DspService extends Service {
    @Override
    public void onCreate() {
        super.onCreate();
        NotificationChannel ch =
                new NotificationChannel("dsp", "DSP", NotificationManager.IMPORTANCE_MIN);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
        startForeground(1, new Notification.Builder(this, "dsp")
                .setSmallIcon(R.drawable.ic_dsp).setContentTitle("DSP").build());
        Engine.get(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}

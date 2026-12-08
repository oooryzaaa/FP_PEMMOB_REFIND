package com.refind.app;

import android.app.Application;
import android.preference.PreferenceManager;

import com.refind.app.util.NotificationHelper;

import org.osmdroid.config.Configuration;

public class ReFindApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        Configuration.getInstance().load(this, PreferenceManager.getDefaultSharedPreferences(this));
        Configuration.getInstance().setUserAgentValue(getPackageName());
        NotificationHelper.createNotificationChannel(this);
    }
}

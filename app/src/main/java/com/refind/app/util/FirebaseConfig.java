package com.refind.app.util;

import android.content.Context;

public final class FirebaseConfig {

    private FirebaseConfig() {
    }

    public static boolean isConfigured(Context context) {
        int id = context.getResources().getIdentifier("google_app_id", "string", context.getPackageName());
        return id != 0;
    }
}

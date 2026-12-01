package com.refind.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseUser;
import com.refind.app.R;
import com.refind.app.data.repository.AuthRepository;
import com.refind.app.ui.auth.LoginActivity;
import com.refind.app.util.FirebaseConfig;

public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        if (!FirebaseConfig.isConfigured(this)) {
            showConfigDialog();
            return;
        }

        new Handler(Looper.getMainLooper()).postDelayed(this::route, 900);
    }

    private void route() {
        FirebaseUser user = new AuthRepository().getCurrentUser();
        Intent intent = new Intent(this, user != null ? MainActivity.class : LoginActivity.class);
        if (user != null) {
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        }
        startActivity(intent);
        finish();
    }

    private void showConfigDialog() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.firebase_missing_title)
                .setMessage(R.string.firebase_missing_message)
                .setCancelable(false)
                .setPositiveButton(R.string.close, (dialog, which) -> finish())
                .show();
    }
}

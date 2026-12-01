package com.refind.app.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.refind.app.R;
import com.refind.app.databinding.ActivityMainBinding;
import com.refind.app.ui.auth.LoginActivity;
import com.refind.app.ui.dashboard.DashboardFragment;
import com.refind.app.ui.maps.MapsFragment;
import com.refind.app.ui.notification.NotificationsFragment;
import com.refind.app.ui.profile.ProfileFragment;
import com.refind.app.ui.report.ReportsFragment;
import com.refind.app.util.FirebaseConfig;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!FirebaseConfig.isConfigured(this) || FirebaseAuth.getInstance().getCurrentUser() == null) {
            openLogin();
            return;
        }

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_reports) {
                replace(new ReportsFragment());
            } else if (id == R.id.nav_maps) {
                replace(new MapsFragment());
            } else if (id == R.id.nav_notifications) {
                replace(new NotificationsFragment());
            } else if (id == R.id.nav_profile) {
                replace(new ProfileFragment());
            } else {
                replace(new DashboardFragment());
            }
            return true;
        });

        if (savedInstanceState == null) {
            binding.bottomNav.setSelectedItemId(R.id.nav_dashboard);
        }
    }

    public void selectTab(int itemId) {
        if (binding != null) {
            binding.bottomNav.setSelectedItemId(itemId);
        }
    }

    private void replace(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }

    private void openLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}

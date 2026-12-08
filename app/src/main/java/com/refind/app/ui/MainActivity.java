package com.refind.app.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.badge.BadgeDrawable;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;
import com.refind.app.R;
import com.refind.app.data.model.AppNotification;
import com.refind.app.data.repository.NotificationRepository;
import com.refind.app.databinding.ActivityMainBinding;
import com.refind.app.ui.auth.LoginActivity;
import com.refind.app.ui.dashboard.DashboardFragment;
import com.refind.app.ui.maps.MapsFragment;
import com.refind.app.ui.nfc.NfcScanActivity;
import com.refind.app.ui.notification.NotificationsFragment;
import com.refind.app.ui.profile.ProfileFragment;
import com.refind.app.ui.report.ReportsFragment;
import com.refind.app.util.FirebaseConfig;
import com.refind.app.util.NotificationHelper;
import com.refind.app.util.RepositoryCallback;

import java.util.List;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private ListenerRegistration unreadRegistration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!FirebaseConfig.isConfigured(this) || FirebaseAuth.getInstance().getCurrentUser() == null) {
            openLogin();
            return;
        }

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        hideNavWhileTyping();

        binding.bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_scan) {
                openScan();
                return false;
            }
            clearBackStack();
            if (id == R.id.nav_reports) {
                replace(new ReportsFragment());
            } else if (id == R.id.nav_notifications) {
                replace(new NotificationsFragment());
            } else if (id == R.id.nav_profile) {
                replace(new ProfileFragment());
            } else {
                replace(new DashboardFragment());
            }
            return true;
        });
        binding.btnScan.setOnClickListener(v -> openScan());

        if (savedInstanceState == null) {
            binding.bottomNav.setSelectedItemId(R.id.nav_dashboard);
        }

        requestNotificationPermission();
        listenUnread();
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS}, 701);
            }
        }
    }

    public void selectTab(int itemId) {
        if (binding != null) {
            binding.bottomNav.setSelectedItemId(itemId);
        }
    }

    /** Map is no longer a tab: it opens from the Dashboard tile "Peta temuan". */
    /**
     * The floating nav pill would sit on top of the keyboard and cover the content (e.g. the
     * search results in Laporan), so hide it while the IME is visible.
     */
    private void hideNavWhileTyping() {
        View root = binding.getRoot();
        root.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(root);
            boolean typing = insets != null && insets.isVisible(WindowInsetsCompat.Type.ime());
            int visibility = typing ? View.GONE : View.VISIBLE;
            if (binding.bottomNav.getVisibility() != visibility) {
                binding.bottomNav.setVisibility(visibility);
                binding.btnScan.setVisibility(visibility);
            }
        });
    }

    public void openMaps() {
        getSupportFragmentManager()
                .beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out,
                        android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragmentContainer, new MapsFragment())
                .addToBackStack("maps")
                .commit();
    }

    private void openScan() {
        startActivity(new Intent(this, NfcScanActivity.class));
    }

    private void listenUnread() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            return;
        }
        unreadRegistration = new NotificationRepository().listenNotifications(user.getUid(),
                new RepositoryCallback<List<AppNotification>>() {
                    @Override
                    public void onSuccess(List<AppNotification> data) {
                        showUnreadDot(hasUnread(data));
                        processSystemNotifications(data);
                    }

                    @Override
                    public void onError(String message) {
                    }
                });
    }

    private void processSystemNotifications(List<AppNotification> data) {
        if (data == null || data.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (AppNotification notification : data) {
            if (!notification.isRead()
                    && notification.getId() != null
                    && !NotificationHelper.isAlreadyShown(this, notification.getId())) {
                if (now - notification.getCreatedAt() <= 600_000) {
                    NotificationHelper.showSystemNotification(this, notification);
                }
                NotificationHelper.markAsShown(this, notification.getId());
            }
        }
    }

    private boolean hasUnread(List<AppNotification> data) {
        if (data == null) {
            return false;
        }
        for (AppNotification notification : data) {
            if (!notification.isRead()) {
                return true;
            }
        }
        return false;
    }

    private void showUnreadDot(boolean visible) {
        if (binding == null) {
            return;
        }
        if (visible) {
            BadgeDrawable badge = binding.bottomNav.getOrCreateBadge(R.id.nav_notifications);
            badge.clearNumber();
            badge.setBackgroundColor(ContextCompat.getColor(this, R.color.primary));
            badge.setVisible(true);
        } else {
            binding.bottomNav.removeBadge(R.id.nav_notifications);
        }
    }

    private void clearBackStack() {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }
    }

    private void replace(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }

    @Override
    protected void onDestroy() {
        if (unreadRegistration != null) {
            unreadRegistration.remove();
        }
        super.onDestroy();
    }

    private void openLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}

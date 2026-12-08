package com.refind.app.ui.notification;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;
import com.refind.app.R;
import com.refind.app.data.model.AppNotification;
import com.refind.app.data.repository.NotificationRepository;
import com.refind.app.databinding.FragmentNotificationsBinding;
import com.refind.app.ui.report.ReportDetailActivity;
import com.refind.app.util.Constants;
import com.refind.app.util.RepositoryCallback;

import java.util.List;

public class NotificationsFragment extends Fragment {

    private FragmentNotificationsBinding binding;
    private NotificationAdapter adapter;
    private final NotificationRepository repository = new NotificationRepository();
    private ListenerRegistration registration;
    private String uid;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentNotificationsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        adapter = new NotificationAdapter(this::openNotification);
        binding.rvNotifications.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvNotifications.setAdapter(adapter);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            return;
        }
        uid = user.getUid();

        registration = repository.listenNotifications(uid, new RepositoryCallback<List<AppNotification>>() {
            @Override
            public void onSuccess(List<AppNotification> data) {
                adapter.submit(data);
                binding.tvEmpty.setVisibility(
                        data == null || data.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
            }
        });

        binding.btnMarkAll.setOnClickListener(v -> repository.markAllRead(uid, new RepositoryCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                Toast.makeText(requireContext(), R.string.mark_all_read, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        }));
    }

    private void openNotification(AppNotification notification) {
        String type = notification.getType();
        boolean hasReport = AppNotification.TYPE_MATCH.equals(type)
                || AppNotification.TYPE_CLAIM.equals(type)
                || AppNotification.TYPE_HANDOVER.equals(type);
        if (hasReport && notification.getRefId() != null && !notification.getRefId().isEmpty()) {
            // Match alerts open "Kandidat cocok" (both reports side by side) for owner and finder
            // alike; it falls back to the report detail when the alert has no match (NFC scan).
            Class<?> target = AppNotification.TYPE_MATCH.equals(type)
                    ? com.refind.app.ui.report.MatchDetailActivity.class
                    : ReportDetailActivity.class;
            Intent intent = new Intent(requireContext(), target);
            intent.putExtra(Constants.EXTRA_REPORT_ID, notification.getRefId());
            startActivity(intent);
        }
    }

    @Override
    public void onDestroyView() {
        if (registration != null) {
            registration.remove();
        }
        super.onDestroyView();
        binding = null;
    }
}

package com.refind.app.ui.report;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;
import com.refind.app.data.model.Report;
import com.refind.app.data.repository.ReportRepository;
import com.refind.app.databinding.ActivityMyReportsBinding;
import com.refind.app.util.Constants;
import com.refind.app.util.RepositoryCallback;

import java.util.List;

/**
 * "Laporan saya": all of the user's own reports in every status (active, with candidate,
 * claimed, returned, withdrawn), so finished or pending-handover reports stay reachable.
 */
public class MyReportsActivity extends AppCompatActivity {

    private ActivityMyReportsBinding binding;
    private ListenerRegistration registration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMyReportsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.btnBack.setOnClickListener(v -> finish());

        ReportAdapter adapter = new ReportAdapter(report -> {
            Intent intent = new Intent(this, ReportDetailActivity.class);
            intent.putExtra(Constants.EXTRA_REPORT_ID, report.getId());
            startActivity(intent);
        });
        binding.rvReports.setLayoutManager(new LinearLayoutManager(this));
        binding.rvReports.setAdapter(adapter);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        registration = new ReportRepository().listenMyReports(user.getUid(), 0,
                new RepositoryCallback<List<Report>>() {
                    @Override
                    public void onSuccess(List<Report> data) {
                        adapter.submit(data);
                        boolean empty = data == null || data.isEmpty();
                        binding.tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
                        binding.rvReports.setVisibility(empty ? View.GONE : View.VISIBLE);
                    }

                    @Override
                    public void onError(String message) {
                        binding.tvEmpty.setVisibility(View.VISIBLE);
                    }
                });
    }

    @Override
    protected void onDestroy() {
        if (registration != null) {
            registration.remove();
        }
        super.onDestroy();
    }
}

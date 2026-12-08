package com.refind.app.ui.dashboard;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.refind.app.R;
import com.refind.app.data.model.MatchCandidate;
import com.refind.app.data.model.Report;
import com.refind.app.databinding.FragmentDashboardBinding;
import com.refind.app.ui.MainActivity;
import com.refind.app.ui.item.ItemsActivity;
import com.refind.app.ui.report.ReportAdapter;
import com.refind.app.ui.report.ReportDetailActivity;
import com.refind.app.ui.report.ReportFormActivity;
import com.refind.app.util.Constants;

import java.util.Locale;

public class DashboardFragment extends Fragment {

    private FragmentDashboardBinding binding;
    private DashboardViewModel viewModel;
    private ReportAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(DashboardViewModel.class);

        adapter = new ReportAdapter(report -> {
            Intent intent = new Intent(requireContext(), ReportDetailActivity.class);
            intent.putExtra(Constants.EXTRA_REPORT_ID, report.getId());
            startActivity(intent);
        });
        binding.rvMyReports.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvMyReports.setAdapter(adapter);

        binding.cardLost.setOnClickListener(v -> openForm(Report.TYPE_LOST));
        binding.cardFound.setOnClickListener(v -> openForm(Report.TYPE_FOUND));
        binding.cardItems.setOnClickListener(v -> startActivity(new Intent(requireContext(), ItemsActivity.class)));
        binding.cardMap.setOnClickListener(v -> ((MainActivity) requireActivity()).openMaps());
        binding.btnSeeCandidates.setOnClickListener(v -> openLatestCandidate());
        binding.btnEmptyLost.setOnClickListener(v -> openForm(Report.TYPE_LOST));
        binding.btnEmptyFound.setOnClickListener(v -> openForm(Report.TYPE_FOUND));
        binding.btnNotifications.setOnClickListener(v -> ((MainActivity) requireActivity()).selectTab(R.id.nav_notifications));
        binding.tvAvatar.setOnClickListener(v -> ((MainActivity) requireActivity()).selectTab(R.id.nav_profile));
        binding.tvSeeAll.setOnClickListener(v -> ((MainActivity) requireActivity()).selectTab(R.id.nav_reports));

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            String displayName = user.getDisplayName();
            if (displayName != null && !displayName.trim().isEmpty()) {
                setAvatarInitial(displayName);
            }
            viewModel.start(user.getUid());
        }

        viewModel.getMyReports().observe(getViewLifecycleOwner(), reports -> {
            adapter.submit(reports);
            boolean empty = reports == null || reports.isEmpty();
            binding.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.sectionReports.setVisibility(empty ? View.GONE : View.VISIBLE);
            binding.rvMyReports.setVisibility(empty ? View.GONE : View.VISIBLE);
        });

        viewModel.getActiveCount().observe(getViewLifecycleOwner(),
                count -> binding.tvActiveCount.setText(String.valueOf(count == null ? 0 : count)));

        viewModel.getMatchCount().observe(getViewLifecycleOwner(),
                count -> {
                    int value = count == null ? 0 : count;
                    binding.tvMatchCount.setText(String.valueOf(value));
                    binding.cardCandidate.setVisibility(value > 0 ? View.VISIBLE : View.GONE);
                });

        viewModel.getUserName().observe(getViewLifecycleOwner(), name -> {
            if (name != null && !name.isEmpty()) {
                binding.tvGreeting.setText(getString(R.string.hello) + ", " + name + " 👋");
                setAvatarInitial(name);
            }
        });
    }

    private void setAvatarInitial(String name) {
        String trimmed = name.trim();
        if (!trimmed.isEmpty()) {
            binding.tvAvatar.setText(trimmed.substring(0, 1).toUpperCase(Locale.ROOT));
        }
    }

    /** Opens the candidate (found report) itself; it has the claim button. */
    private void openLatestCandidate() {
        MatchCandidate match = viewModel.getLatestMatch().getValue();
        if (match == null || match.getFoundReportId() == null || match.getFoundReportId().isEmpty()) {
            ((MainActivity) requireActivity()).selectTab(R.id.nav_reports);
            return;
        }
        Intent intent = new Intent(requireContext(), ReportDetailActivity.class);
        intent.putExtra(Constants.EXTRA_REPORT_ID, match.getFoundReportId());
        startActivity(intent);
    }

    private void openForm(String type) {
        Intent intent = new Intent(requireContext(), ReportFormActivity.class);
        intent.putExtra(Constants.EXTRA_REPORT_TYPE, type);
        startActivity(intent);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}

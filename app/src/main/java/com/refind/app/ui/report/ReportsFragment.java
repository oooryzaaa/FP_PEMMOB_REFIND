package com.refind.app.ui.report;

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

import com.refind.app.data.model.Report;
import com.refind.app.databinding.FragmentReportsBinding;
import com.refind.app.util.Constants;

public class ReportsFragment extends Fragment {

    private FragmentReportsBinding binding;
    private ReportViewModel viewModel;
    private ReportAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentReportsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(ReportViewModel.class);

        adapter = new ReportAdapter(report -> {
            Intent intent = new Intent(requireContext(), ReportDetailActivity.class);
            intent.putExtra(Constants.EXTRA_REPORT_ID, report.getId());
            startActivity(intent);
        });
        binding.rvReports.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvReports.setAdapter(adapter);

        binding.chipAll.setOnClickListener(v -> viewModel.observeActiveReports(null));
        binding.chipLost.setOnClickListener(v -> viewModel.observeActiveReports(Report.TYPE_LOST));
        binding.chipFound.setOnClickListener(v -> viewModel.observeActiveReports(Report.TYPE_FOUND));

        viewModel.getReports().observe(getViewLifecycleOwner(), reports -> {
            adapter.submit(reports);
            binding.tvEmpty.setVisibility(
                    reports == null || reports.isEmpty() ? View.VISIBLE : View.GONE);
        });

        viewModel.observeActiveReports(null);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}

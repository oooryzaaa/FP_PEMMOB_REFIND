package com.refind.app.ui.report;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.refind.app.R;
import com.refind.app.data.model.Report;
import com.refind.app.databinding.FragmentReportsBinding;
import com.refind.app.util.Constants;

import java.util.List;

public class ReportsFragment extends Fragment {

    /** Activity-scoped so the search query and type filter survive tab switches and rotation. */
    private static final String VIEW_MODEL_KEY = "reports_tab";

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
        viewModel = new ViewModelProvider(requireActivity()).get(VIEW_MODEL_KEY, ReportViewModel.class);

        adapter = new ReportAdapter(report -> {
            Intent intent = new Intent(requireContext(), ReportDetailActivity.class);
            intent.putExtra(Constants.EXTRA_REPORT_ID, report.getId());
            startActivity(intent);
        });
        binding.rvReports.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvReports.setAdapter(adapter);
        binding.rvReports.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    hideKeyboard();
                }
            }
        });

        setupSearch();
        setupTypeFilter();

        viewModel.getVisibleReports().observe(getViewLifecycleOwner(), this::render);
        viewModel.ensureActiveReports();
    }

    private void setupSearch() {
        String query = viewModel.getQuery();
        binding.etSearch.setText(query);
        binding.etSearch.setSelection(query.length());
        binding.tilSearch.setEndIconVisible(!query.isEmpty());

        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                binding.tilSearch.setEndIconVisible(s.length() > 0);
                viewModel.setQuery(s.toString());
            }
        });
        binding.etSearch.setOnEditorActionListener((v, actionId, event) -> {
            boolean enterKey = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_SEARCH || enterKey) {
                viewModel.setQueryNow(textOf());
                hideKeyboard();
                return true;
            }
            return false;
        });
        binding.tilSearch.setEndIconOnClickListener(v -> {
            binding.etSearch.setText("");
            viewModel.setQueryNow("");
        });
    }

    private void setupTypeFilter() {
        String type = viewModel.getActiveType();
        if (Report.TYPE_LOST.equals(type)) {
            binding.chipGroup.check(R.id.chipLost);
        } else if (Report.TYPE_FOUND.equals(type)) {
            binding.chipGroup.check(R.id.chipFound);
        } else {
            binding.chipGroup.check(R.id.chipAll);
        }
        binding.chipAll.setOnClickListener(v -> viewModel.observeActiveReports(null));
        binding.chipLost.setOnClickListener(v -> viewModel.observeActiveReports(Report.TYPE_LOST));
        binding.chipFound.setOnClickListener(v -> viewModel.observeActiveReports(Report.TYPE_FOUND));
    }

    private void render(@Nullable List<Report> reports) {
        adapter.submit(reports);
        boolean empty = reports == null || reports.isEmpty();
        binding.tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        // Let the empty state sit right under the filters instead of below an empty list.
        binding.rvReports.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (!empty) {
            return;
        }
        String query = ReportViewModel.normalize(viewModel.getQuery());
        if (query.isEmpty()) {
            binding.tvEmpty.setText(R.string.empty_reports);
        } else {
            binding.tvEmpty.setText(getString(R.string.search_empty, query));
        }
    }

    private String textOf() {
        return binding.etSearch.getText() == null ? "" : binding.etSearch.getText().toString();
    }

    private void hideKeyboard() {
        if (binding == null) {
            return;
        }
        InputMethodManager imm = (InputMethodManager)
                requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(binding.etSearch.getWindowToken(), 0);
        }
        binding.etSearch.clearFocus();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}

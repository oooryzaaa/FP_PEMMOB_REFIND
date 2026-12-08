package com.refind.app.ui.claim;

import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.refind.app.R;
import com.refind.app.data.model.Report;
import com.refind.app.databinding.ActivityClaimBinding;
import com.refind.app.sensor.BiometricHelper;
import com.refind.app.util.Constants;

public class ClaimActivity extends AppCompatActivity {

    private ActivityClaimBinding binding;
    private ClaimViewModel viewModel;
    private String reportId;
    private String matchId = "";
    private Report report;
    /** Last attempt count rendered, so a rotation does not replay the "wrong answer" snackbar. */
    private int renderedAttempts = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityClaimBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        reportId = getIntent().getStringExtra(Constants.EXTRA_REPORT_ID);
        String extraMatch = getIntent().getStringExtra(Constants.EXTRA_MATCH_ID);
        if (extraMatch != null) {
            matchId = extraMatch;
        }
        if (reportId == null || reportId.isEmpty()) {
            finish();
            return;
        }

        viewModel = new ViewModelProvider(this).get(ClaimViewModel.class);
        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnVerify.setOnClickListener(v -> submitAnswer());

        viewModel.getAttempts().observe(this, this::renderAttempts);
        viewModel.getSubmitting().observe(this, busy -> updateVerifyEnabled());
        viewModel.getAttemptsLoaded().observe(this, loaded -> updateVerifyEnabled());

        viewModel.getReport().observe(this, data -> {
            report = data;
            if (data != null) {
                binding.tvQuestion.setText(data.getVerificationQuestion());
            }
        });

        viewModel.getClaimCreated().observe(this, created -> {
            updateVerifyEnabled();
            if (Boolean.TRUE.equals(created)) {
                requestFingerprint();
            }
        });

        viewModel.getApproved().observe(this, approved -> {
            if (Boolean.TRUE.equals(approved)) {
                Toast.makeText(this, R.string.claim_approved, Toast.LENGTH_LONG).show();
                finish();
            }
        });

        viewModel.getError().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
            }
        });

        viewModel.loadReport(reportId);
    }

    private void submitAnswer() {
        if (report == null) {
            return;
        }
        String question = report.getVerificationQuestion();
        if (question == null || question.trim().isEmpty()) {
            Snackbar.make(binding.getRoot(), R.string.claim_unavailable, Snackbar.LENGTH_LONG).show();
            return;
        }
        String answer = binding.etAnswer.getText() == null
                ? "" : binding.etAnswer.getText().toString().trim();
        if (answer.isEmpty()) {
            Snackbar.make(binding.getRoot(), R.string.fill_fields, Snackbar.LENGTH_SHORT).show();
            return;
        }
        viewModel.submitClaim(report, matchId, answer);
    }

    private void renderAttempts(Integer value) {
        int attempts = value == null ? 0 : value;
        binding.tvAttempts.setText(getString(R.string.attempts, attempts));
        if (attempts >= ClaimViewModel.MAX_ATTEMPTS) {
            binding.tvInfo.setText(R.string.claim_rejected);
        } else if (renderedAttempts >= 0 && attempts > renderedAttempts
                && Boolean.TRUE.equals(viewModel.getAttemptsLoaded().getValue())) {
            // Only a fresh wrong answer, not the stored count arriving on open.
            Snackbar.make(binding.getRoot(),
                    getString(R.string.wrong_answer, ClaimViewModel.MAX_ATTEMPTS - attempts),
                    Snackbar.LENGTH_LONG).show();
        }
        renderedAttempts = attempts;
        updateVerifyEnabled();
    }

    private void updateVerifyEnabled() {
        Integer attempts = viewModel.getAttempts().getValue();
        boolean busy = Boolean.TRUE.equals(viewModel.getSubmitting().getValue());
        boolean created = Boolean.TRUE.equals(viewModel.getClaimCreated().getValue());
        boolean exhausted = attempts != null && attempts >= ClaimViewModel.MAX_ATTEMPTS;
        boolean loaded = Boolean.TRUE.equals(viewModel.getAttemptsLoaded().getValue());
        binding.btnVerify.setEnabled(loaded && !busy && !created && !exhausted);
    }

    private void requestFingerprint() {
        if (BiometricHelper.canAuthenticate(this)) {
            BiometricHelper.show(this,
                    getString(R.string.fingerprint_title),
                    getString(R.string.claim_fingerprint_subtitle),
                    new BiometricHelper.Callback() {
                        @Override
                        public void onSuccess() {
                            viewModel.approveAfterBiometric(reportId);
                        }

                        @Override
                        public void onError(String message) {
                            Toast.makeText(ClaimActivity.this, message, Toast.LENGTH_SHORT).show();
                        }
                    });
        } else {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.fingerprint_title)
                    .setMessage(R.string.claim_fingerprint_subtitle)
                    .setPositiveButton(android.R.string.ok,
                            (dialog, which) -> viewModel.approveAfterBiometric(reportId))
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        }
    }

}

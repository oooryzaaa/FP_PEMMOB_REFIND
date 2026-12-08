package com.refind.app.ui.nfc;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.os.Bundle;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.refind.app.R;
import com.refind.app.data.model.Item;
import com.refind.app.data.model.Report;
import com.refind.app.data.repository.ItemRepository;
import com.refind.app.databinding.ActivityNfcScanBinding;
import com.refind.app.sensor.NfcHelper;
import com.refind.app.ui.report.ReportFormActivity;
import com.refind.app.util.Constants;
import com.refind.app.util.RepositoryCallback;

import java.util.concurrent.atomic.AtomicBoolean;

public class NfcScanActivity extends AppCompatActivity {

    private static final int MAX_FAILED_SCANS = 3;

    private ActivityNfcScanBinding binding;
    private ObjectAnimator pulse;
    private ItemRepository itemRepository;
    private NfcAdapter nfcAdapter;
    private boolean scanOnly;
    private int failedScans = 0;
    private final AtomicBoolean processingTag = new AtomicBoolean(false);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityNfcScanBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        startPulse();
        itemRepository = new ItemRepository();
        scanOnly = getIntent().getBooleanExtra(Constants.EXTRA_NFC_SCAN_ONLY, false);

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnSimulate.setOnClickListener(v -> showSimulationDialog());
        binding.btnNfcSettings.setOnClickListener(v -> openNfcSettings());
        binding.btnFallbackFound.setOnClickListener(v -> openFoundForm(null, null));

        nfcAdapter = NfcAdapter.getDefaultAdapter(this);
        updateNfcUiState();
    }

    private void updateNfcUiState() {
        if (nfcAdapter == null) {
            binding.tvStatus.setText(R.string.nfc_not_supported);
            binding.btnNfcSettings.setVisibility(View.GONE);
        } else if (!nfcAdapter.isEnabled()) {
            binding.tvStatus.setText(R.string.nfc_disabled);
            binding.btnNfcSettings.setVisibility(View.VISIBLE);
        } else {
            binding.tvStatus.setText(R.string.nfc_instruction);
            binding.btnNfcSettings.setVisibility(View.GONE);
        }
    }

    private void openNfcSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_NFC_SETTINGS));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void showSimulationDialog() {
        EditText input = new EditText(this);
        input.setHint("ID tag, contoh: item-123");
        new AlertDialog.Builder(this)
                .setTitle(R.string.nfc_title)
                .setMessage(R.string.nfc_simulate_hint)
                .setView(input)
                .setPositiveButton(android.R.string.ok,
                        (dialog, which) -> handleTagId(input.getText().toString()))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void onNfcTagDiscovered(Tag tag) {
        if (!processingTag.compareAndSet(false, true)) {
            return;
        }
        String tagId = NfcHelper.readTagIdentifier(tag);
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) {
                processingTag.set(false);
                return;
            }
            binding.ivNfc.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
            if (tagId == null || tagId.isEmpty()) {
                processingTag.set(false);
                recordFailedScan(null);
                return;
            }
            handleTagId(tagId);
        });
    }

    private void handleTagId(String tagId) {
        if (tagId == null || tagId.trim().isEmpty()) {
            processingTag.set(false);
            recordFailedScan(null);
            return;
        }
        String cleanId = tagId.trim();
        if (scanOnly) {
            processingTag.set(false);
            Intent result = new Intent();
            result.putExtra(Constants.EXTRA_NFC_TAG_ID, cleanId);
            setResult(RESULT_OK, result);
            finish();
            return;
        }
        binding.progress.setVisibility(View.VISIBLE);
        itemRepository.getItemByNfcTag(cleanId, new RepositoryCallback<Item>() {
            @Override
            public void onSuccess(Item data) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                binding.progress.setVisibility(View.GONE);
                if (data != null) {
                    showMatchedItemDialog(data, cleanId);
                } else {
                    processingTag.set(false);
                    recordFailedScan(cleanId);
                }
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                binding.progress.setVisibility(View.GONE);
                processingTag.set(false);
                Toast.makeText(NfcScanActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showMatchedItemDialog(Item item, String tagId) {
        String name = safeText(item.getName());
        String category = safeText(item.getCategory());
        String color = safeText(item.getColor());
        String message = getString(R.string.nfc_tag_found_message, name, category, color, tagId);

        new AlertDialog.Builder(this)
                .setTitle(R.string.nfc_tag_found)
                .setMessage(message)
                .setPositiveButton(R.string.nfc_create_found_report,
                        (dialog, which) -> openFoundForm(item, tagId))
                .setNegativeButton(android.R.string.cancel,
                        (dialog, which) -> processingTag.set(false))
                .setOnCancelListener(dialog -> processingTag.set(false))
                .show();
    }

    private void recordFailedScan(String detectedTagId) {
        failedScans++;
        int shownAttempt = Math.min(failedScans, MAX_FAILED_SCANS);
        if (detectedTagId != null && !detectedTagId.isEmpty()) {
            binding.tvSubtitle.setText(getString(R.string.nfc_tag_unregistered, detectedTagId, shownAttempt));
            Toast.makeText(this,
                    getString(R.string.nfc_tag_unregistered, detectedTagId, shownAttempt),
                    Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, R.string.nfc_tag_unknown, Toast.LENGTH_SHORT).show();
        }
        if (failedScans >= MAX_FAILED_SCANS) {
            binding.tvSubtitle.setText(R.string.nfc_fallback_prompt);
            binding.btnFallbackFound.setVisibility(View.VISIBLE);
        }
    }

    private void openFoundForm(Item item, String tagId) {
        Intent intent = new Intent(this, ReportFormActivity.class);
        intent.putExtra(Constants.EXTRA_REPORT_TYPE, Report.TYPE_FOUND);
        if (tagId != null && !tagId.isEmpty()) {
            intent.putExtra(Constants.EXTRA_NFC_TAG_ID, tagId);
        }
        if (item != null) {
            if (item.getName() != null && !item.getName().trim().isEmpty()) {
                intent.putExtra(Constants.EXTRA_PREFILL_ITEM_NAME, item.getName());
            }
            if (item.getCategory() != null && !item.getCategory().trim().isEmpty()) {
                intent.putExtra(Constants.EXTRA_PREFILL_CATEGORY, item.getCategory());
            }
            if (item.getColor() != null && !item.getColor().trim().isEmpty()) {
                intent.putExtra(Constants.EXTRA_PREFILL_COLOR, item.getColor());
            }
        }
        startActivity(intent);
        finish();
    }

    private String safeText(String value) {
        return value == null || value.trim().isEmpty() ? "-" : value.trim();
    }

    /** NFC ready state pulses (DESIGN.md 7: progress-type loop, max 400ms per beat). */
    private void startPulse() {
        pulse = ObjectAnimator.ofPropertyValuesHolder(binding.nfcPulse,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 0.85f, 1f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.85f, 1f),
                PropertyValuesHolder.ofFloat(View.ALPHA, 1f, 0.35f));
        pulse.setDuration(400);
        pulse.setStartDelay(0);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.setRepeatMode(ValueAnimator.REVERSE);
        pulse.setInterpolator(new AccelerateDecelerateInterpolator());
        pulse.start();
    }

    @Override
    protected void onDestroy() {
        if (pulse != null) {
            pulse.cancel();
        }
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateNfcUiState();
        if (nfcAdapter != null && nfcAdapter.isEnabled()) {
            nfcAdapter.enableReaderMode(this, this::onNfcTagDiscovered, NfcHelper.READER_FLAGS, null);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (nfcAdapter != null) {
            nfcAdapter.disableReaderMode(this);
        }
    }
}

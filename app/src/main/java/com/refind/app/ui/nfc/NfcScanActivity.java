package com.refind.app.ui.nfc;

import android.app.PendingIntent;
import android.content.Intent;
import android.content.IntentFilter;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.os.Build;
import android.os.Bundle;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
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

public class NfcScanActivity extends AppCompatActivity {

    private ActivityNfcScanBinding binding;
    private ObjectAnimator pulse;
    private ItemRepository itemRepository;
    private NfcAdapter nfcAdapter;
    private boolean scanOnly;
    private PendingIntent nfcPendingIntent;
    private IntentFilter[] nfcFilters;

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

        nfcAdapter = NfcAdapter.getDefaultAdapter(this);
        if (nfcAdapter == null) {
            binding.tvStatus.setText(R.string.nfc_not_supported);
        } else if (!nfcAdapter.isEnabled()) {
            binding.tvStatus.setText(R.string.nfc_disabled);
        }
        setupNfcDispatch();
    }

    private void setupNfcDispatch() {
        if (nfcAdapter == null) {
            return;
        }
        Intent intent = new Intent(this, getClass()).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            flags |= PendingIntent.FLAG_MUTABLE;
        }
        nfcPendingIntent = PendingIntent.getActivity(this, 0, intent, flags);

        IntentFilter ndef = new IntentFilter(NfcAdapter.ACTION_NDEF_DISCOVERED);
        try {
            ndef.addDataType("*/*");
        } catch (IntentFilter.MalformedMimeTypeException e) {
            // ignore
        }
        nfcFilters = new IntentFilter[]{
                ndef,
                new IntentFilter(NfcAdapter.ACTION_TECH_DISCOVERED),
                new IntentFilter(NfcAdapter.ACTION_TAG_DISCOVERED)
        };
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

    private void handleTagId(String tagId) {
        if (tagId == null || tagId.trim().isEmpty()) {
            Toast.makeText(this, R.string.nfc_tag_unknown, Toast.LENGTH_SHORT).show();
            return;
        }
        binding.progress.setVisibility(View.VISIBLE);
        String cleanId = tagId.trim();
        if (scanOnly) {
            Intent result = new Intent();
            result.putExtra(Constants.EXTRA_NFC_TAG_ID, cleanId);
            setResult(RESULT_OK, result);
            finish();
            return;
        }
        itemRepository.getItemByNfcTag(cleanId, new RepositoryCallback<Item>() {
            @Override
            public void onSuccess(Item data) {
                binding.progress.setVisibility(View.GONE);
                Toast.makeText(NfcScanActivity.this,
                        data != null ? R.string.nfc_tag_found : R.string.nfc_tag_unknown,
                        Toast.LENGTH_SHORT).show();

                Intent intent = new Intent(NfcScanActivity.this, ReportFormActivity.class);
                intent.putExtra(Constants.EXTRA_REPORT_TYPE, Report.TYPE_FOUND);
                intent.putExtra(Constants.EXTRA_NFC_TAG_ID, cleanId);
                startActivity(intent);
                finish();
            }

            @Override
            public void onError(String message) {
                binding.progress.setVisibility(View.GONE);
                Toast.makeText(NfcScanActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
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
        if (nfcAdapter != null && nfcAdapter.isEnabled() && nfcPendingIntent != null) {
            nfcAdapter.enableForegroundDispatch(this, nfcPendingIntent, nfcFilters, null);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (nfcAdapter != null) {
            nfcAdapter.disableForegroundDispatch(this);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        Tag tag = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG);
        if (tag == null) {
            return;
        }
        String itemId = NfcHelper.readItemId(tag);
        if (itemId == null || itemId.isEmpty()) {
            Toast.makeText(this, R.string.nfc_tag_unknown, Toast.LENGTH_SHORT).show();
            return;
        }
        handleTagId(itemId);
    }
}

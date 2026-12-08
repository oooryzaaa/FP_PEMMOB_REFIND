package com.refind.app.ui.report;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.location.Address;
import android.location.Geocoder;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.chip.Chip;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseUser;
import com.refind.app.R;
import com.refind.app.data.model.Report;
import com.refind.app.databinding.ActivityReportFormBinding;
import com.refind.app.ml.ImageFeatureAnalyzer;
import com.refind.app.sensor.LocationHelper;
import com.refind.app.ui.maps.LocationPickerActivity;
import com.refind.app.util.Constants;
import com.refind.app.util.DateUtils;
import com.refind.app.util.PhotoPicker;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ReportFormActivity extends AppCompatActivity {

    private static final int REQUEST_LOCATION = 601;

    private ActivityReportFormBinding binding;
    private ReportViewModel viewModel;
    private ImageFeatureAnalyzer analyzer;
    private LocationHelper locationHelper;
    private Bitmap selectedPhoto;
    private String type = Report.TYPE_LOST;
    private String nfcTagId;
    /** Set when the finder came from someone's lost report ("Aku menemukan barang ini"). */
    private String targetLostId;
    private boolean addressManuallyEdited;
    private boolean settingAddress;
    private int addressLookupGeneration;
    private final ExecutorService geocoderExecutor = Executors.newSingleThreadExecutor();
    private double latitude = Constants.DEFAULT_LATITUDE;
    private double longitude = Constants.DEFAULT_LONGITUDE;
    private long occurredAt = System.currentTimeMillis();

    private final PhotoPicker photoPicker = new PhotoPicker(this, photo -> {
        selectedPhoto = photo;
        binding.ivPhoto.setImageBitmap(photo);
    });

    private final ActivityResultLauncher<Intent> locationPicker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    latitude = result.getData().getDoubleExtra(Constants.EXTRA_LATITUDE, latitude);
                    longitude = result.getData().getDoubleExtra(Constants.EXTRA_LONGITUDE, longitude);
                    updateLocationText();
                }
            });

    private final ActivityResultLauncher<Intent> nfcScanner = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    nfcTagId = result.getData().getStringExtra(Constants.EXTRA_NFC_TAG_ID);
                    if (nfcTagId != null && !nfcTagId.isEmpty()) {
                        binding.chipNfcYes.setChecked(true);
                        binding.tvNfcStatus.setText(R.string.nfc_tag_attached);
                        binding.tvNfcStatus.setVisibility(View.VISIBLE);
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityReportFormBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(ReportViewModel.class);
        analyzer = new ImageFeatureAnalyzer();
        locationHelper = new LocationHelper(this);

        if (getIntent().hasExtra(Constants.EXTRA_REPORT_TYPE)) {
            type = getIntent().getStringExtra(Constants.EXTRA_REPORT_TYPE);
        }
        nfcTagId = getIntent().getStringExtra(Constants.EXTRA_NFC_TAG_ID);
        targetLostId = getIntent().getStringExtra(Constants.EXTRA_TARGET_LOST_ID);

        boolean isFound = Report.TYPE_FOUND.equals(type);
        binding.tvTitle.setText(isFound ? R.string.form_found_title : R.string.form_lost_title);
        binding.groupNfc.setVisibility(isFound ? View.VISIBLE : View.GONE);
        binding.groupVerification.setVisibility(isFound ? View.VISIBLE : View.GONE);

        setupCategoryChips();
        applyIntentPrefill();
        prefillFromTargetLost();
        setupNfcQuestion();
        setupAddressField();
        binding.tvDateTime.setText(DateUtils.format(occurredAt));
        updateLocationText();

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnPhoto.setOnClickListener(v -> photoPicker.show());
        binding.ivPhoto.setOnClickListener(v -> photoPicker.show());
        binding.btnDateTime.setOnClickListener(v -> showDatePicker());
        binding.btnPickLocation.setOnClickListener(v -> {
            Intent intent = new Intent(this, LocationPickerActivity.class);
            intent.putExtra(Constants.EXTRA_LATITUDE, latitude);
            intent.putExtra(Constants.EXTRA_LONGITUDE, longitude);
            locationPicker.launch(intent);
        });
        binding.btnSubmit.setOnClickListener(v -> submit());

        if (hasLocationPermission()) {
            fetchLocation();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            }, REQUEST_LOCATION);
        }

        viewModel.getSubmitState().observe(this, state -> {
            binding.progress.setVisibility(state.loading ? View.VISIBLE : View.GONE);
            binding.btnSubmit.setEnabled(!state.loading);
            if (state.report != null) {
                if (state.report.isPhotoUploadFailed()) {
                    Toast.makeText(this, R.string.photo_upload_failed, Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, R.string.report_saved, Toast.LENGTH_SHORT).show();
                }
                Intent intent = new Intent(this, ReportDetailActivity.class);
                intent.putExtra(Constants.EXTRA_REPORT_ID, state.report.getId());
                startActivity(intent);
                finish();
            } else if (state.error != null && !state.error.isEmpty()) {
                Snackbar.make(binding.getRoot(), state.error, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void setupCategoryChips() {
        for (String category : getResources().getStringArray(R.array.report_categories)) {
            Chip chip = (Chip) getLayoutInflater().inflate(
                    R.layout.item_report_category_chip, binding.chipGroupCategory, false);
            chip.setId(View.generateViewId());
            chip.setText(category);
            binding.chipGroupCategory.addView(chip);
        }
    }

    /** Prefills fields when launched from Scan NFC with a matched registered item. */
    private void applyIntentPrefill() {
        String itemName = getIntent().getStringExtra(Constants.EXTRA_PREFILL_ITEM_NAME);
        if (itemName != null && !itemName.trim().isEmpty()) {
            binding.etName.setText(itemName);
        }
        String color = getIntent().getStringExtra(Constants.EXTRA_PREFILL_COLOR);
        if (color != null && !color.trim().isEmpty()) {
            binding.etColor.setText(color);
        }
        String category = getIntent().getStringExtra(Constants.EXTRA_PREFILL_CATEGORY);
        if (category != null) {
            for (int i = 0; i < binding.chipGroupCategory.getChildCount(); i++) {
                View child = binding.chipGroupCategory.getChildAt(i);
                if (child instanceof Chip
                        && category.trim().equalsIgnoreCase(((Chip) child).getText().toString().trim())) {
                    binding.chipGroupCategory.check(child.getId());
                    break;
                }
            }
        }
    }

    private void prefillFromTargetLost() {
        if (targetLostId == null || !Report.TYPE_FOUND.equals(type)) {
            targetLostId = null;
            return;
        }
        // The owner is already known, so the "Barang punya stiker NFC?" step is not needed.
        binding.groupNfc.setVisibility(View.GONE);
        viewModel.loadReport(targetLostId, lost -> {
            if (lost == null || binding == null) {
                return;
            }
            binding.tvTargetLost.setText(getString(R.string.found_it_form_hint, lost.getItemName()));
            binding.tvTargetLost.setVisibility(View.VISIBLE);
            if (textOf(binding.etName).isEmpty()) {
                binding.etName.setText(lost.getItemName());
            }
            if (textOf(binding.etColor).isEmpty() && lost.getColor() != null) {
                binding.etColor.setText(lost.getColor());
            }
            if (binding.chipGroupCategory.getCheckedChipId() == View.NO_ID && lost.getCategory() != null) {
                for (int i = 0; i < binding.chipGroupCategory.getChildCount(); i++) {
                    View child = binding.chipGroupCategory.getChildAt(i);
                    if (child instanceof Chip
                            && lost.getCategory().equalsIgnoreCase(((Chip) child).getText().toString().trim())) {
                        ((Chip) child).setChecked(true);
                        break;
                    }
                }
            }
        });
    }

    private void setupNfcQuestion() {
        binding.btnScanNfc.setOnClickListener(v -> {
            Intent intent = new Intent(this, com.refind.app.ui.nfc.NfcScanActivity.class);
            intent.putExtra(Constants.EXTRA_NFC_SCAN_ONLY, true);
            nfcScanner.launch(intent);
        });
        binding.chipNfcYes.setOnCheckedChangeListener((button, checked) ->
                binding.btnScanNfc.setVisibility(checked ? View.VISIBLE : View.GONE));
        binding.chipNfcNo.setOnCheckedChangeListener((button, checked) -> {
            if (checked) {
                nfcTagId = null;
                binding.tvNfcStatus.setVisibility(View.GONE);
            }
        });
        if (nfcTagId != null && !nfcTagId.isEmpty()) {
            binding.chipNfcYes.setChecked(true);
            binding.tvNfcStatus.setText(R.string.nfc_tag_attached);
            binding.tvNfcStatus.setVisibility(View.VISIBLE);
        }
    }

    private void setupAddressField() {
        binding.etAddress.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!settingAddress) {
                    addressManuallyEdited = true;
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void showDatePicker() {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(occurredAt);
        new android.app.DatePickerDialog(this, (view, year, month, day) -> {
            calendar.set(year, month, day);
            occurredAt = calendar.getTimeInMillis();
            binding.tvDateTime.setText(DateUtils.format(occurredAt));
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)).show();
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void fetchLocation() {
        if (!hasLocationPermission()) {
            return;
        }
        locationHelper.getCurrentLocation(new LocationHelper.Callback() {
            @Override
            public void onLocation(double lat, double lng) {
                latitude = lat;
                longitude = lng;
                updateLocationText();
            }

            @Override
            public void onError(String message) {
            }
        });
    }

    private void updateLocationText() {
        binding.tvLocation.setText(String.format(Locale.US, "%.5f, %.5f", latitude, longitude));
        lookupAddress(latitude, longitude);
    }

    private void lookupAddress(double lat, double lng) {
        if (addressManuallyEdited || !Geocoder.isPresent()) {
            return;
        }
        int requestId = ++addressLookupGeneration;
        geocoderExecutor.execute(() -> {
            String placeName = null;
            try {
                List<Address> results = new Geocoder(this, Locale.getDefault())
                        .getFromLocation(lat, lng, 1);
                if (results != null && !results.isEmpty()) {
                    placeName = results.get(0).getAddressLine(0);
                }
            } catch (java.io.IOException | IllegalArgumentException e) {
                // The editable location field remains available when reverse geocoding fails.
            }
            String resolvedName = placeName;
            runOnUiThread(() -> {
                if (binding == null || addressManuallyEdited || requestId != addressLookupGeneration
                        || resolvedName == null || resolvedName.trim().isEmpty()) {
                    return;
                }
                settingAddress = true;
                binding.etAddress.setText(resolvedName);
                settingAddress = false;
            });
        });
    }

    private void submit() {
        String name = textOf(binding.etName);
        String category = selectedCategory();
        String color = textOf(binding.etColor);
        String description = textOf(binding.etDescription);
        String address = textOf(binding.etAddress);
        String question = textOf(binding.etQuestion);
        String answer = textOf(binding.etAnswer);

        if (name.isEmpty() || category.isEmpty() || description.isEmpty()) {
            Snackbar.make(binding.getRoot(), R.string.required_fields, Snackbar.LENGTH_SHORT).show();
            return;
        }
        if (Report.TYPE_FOUND.equals(type) && (question.isEmpty() || answer.isEmpty())) {
            Snackbar.make(binding.getRoot(), R.string.verification_required, Snackbar.LENGTH_SHORT).show();
            return;
        }

        if (selectedPhoto != null) {
            binding.progress.setVisibility(View.VISIBLE);
            binding.btnSubmit.setEnabled(false);
            analyzer.analyze(selectedPhoto, (labels, dominantColor) ->
                    saveReport(name, category, color, description, address, question, answer,
                            labels, dominantColor));
        } else {
            saveReport(name, category, color, description, address, question, answer, null, null);
        }
    }

    private void saveReport(String name, String category, String color, String description,
                            String address, String question, String answer,
                            List<String> labels, String dominantColor) {
        FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Snackbar.make(binding.getRoot(), R.string.error_generic, Snackbar.LENGTH_SHORT).show();
            return;
        }

        Report report = new Report();
        report.setType(type);
        report.setReporterId(user.getUid());
        report.setReporterName(user.getDisplayName() != null ? user.getDisplayName() : user.getEmail());
        report.setItemName(name);
        report.setCategory(category);
        report.setColor(color);
        report.setDescription(description);
        report.setAddress(address);
        report.setNfcTagId(nfcTagId);
        report.setLatitude(latitude);
        report.setLongitude(longitude);
        report.setOccurredAt(occurredAt);
        report.setMlLabels(labels);
        report.setDominantColorHex(dominantColor);
        report.setCreatedAt(System.currentTimeMillis());
        report.setStatus(Report.STATUS_ACTIVE);
        if (Report.TYPE_FOUND.equals(type)) {
            report.setVerificationQuestion(question);
            report.setVerificationAnswer(answer);
        }

        binding.progress.setVisibility(View.VISIBLE);
        binding.btnSubmit.setEnabled(false);
        viewModel.submitReport(report, selectedPhoto, targetLostId);
    }

    private String textOf(android.widget.TextView input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    private String selectedCategory() {
        int checkedId = binding.chipGroupCategory.getCheckedChipId();
        if (checkedId == View.NO_ID) {
            return "";
        }
        Chip chip = binding.chipGroupCategory.findViewById(checkedId);
        return chip == null ? "" : chip.getText().toString();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_LOCATION && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            fetchLocation();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        geocoderExecutor.shutdownNow();
        if (analyzer != null) {
            analyzer.close();
        }
    }
}

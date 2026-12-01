package com.refind.app.ui.report;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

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

import java.io.InputStream;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class ReportFormActivity extends AppCompatActivity {

    private static final int REQUEST_LOCATION = 601;

    private ActivityReportFormBinding binding;
    private ReportViewModel viewModel;
    private ImageFeatureAnalyzer analyzer;
    private LocationHelper locationHelper;
    private Bitmap selectedPhoto;
    private String type = Report.TYPE_LOST;
    private String nfcTagId;
    private double latitude = Constants.DEFAULT_LATITUDE;
    private double longitude = Constants.DEFAULT_LONGITUDE;
    private long occurredAt = System.currentTimeMillis();

    private final ActivityResultLauncher<String> photoPicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    loadPhoto(uri);
                }
            });

    private final ActivityResultLauncher<Intent> locationPicker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    latitude = result.getData().getDoubleExtra(Constants.EXTRA_LATITUDE, latitude);
                    longitude = result.getData().getDoubleExtra(Constants.EXTRA_LONGITUDE, longitude);
                    updateLocationText();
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

        boolean isFound = Report.TYPE_FOUND.equals(type);
        binding.tvTitle.setText(isFound ? R.string.form_found_title : R.string.form_lost_title);
        binding.groupVerification.setVisibility(isFound ? View.VISIBLE : View.GONE);

        setupCategoryDropdown();
        binding.tvDateTime.setText(DateUtils.format(occurredAt));
        updateLocationText();

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnPhoto.setOnClickListener(v -> photoPicker.launch("image/*"));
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
                Toast.makeText(this, R.string.report_saved, Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(this, ReportDetailActivity.class);
                intent.putExtra(Constants.EXTRA_REPORT_ID, state.report.getId());
                startActivity(intent);
                finish();
            } else if (state.error != null && !state.error.isEmpty()) {
                Snackbar.make(binding.getRoot(), state.error, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void setupCategoryDropdown() {
        String[] categories = {"Elektronik", "Aksesoris", "Tas", "Dokumen", "Pakaian", "Kunci", "Lainnya"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_list_item_1, categories);
        binding.etCategory.setAdapter(adapter);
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

    private void loadPhoto(Uri uri) {
        try {
            InputStream stream = getContentResolver().openInputStream(uri);
            selectedPhoto = BitmapFactory.decodeStream(stream);
            if (stream != null) {
                stream.close();
            }
            binding.ivPhoto.setImageBitmap(selectedPhoto);
        } catch (Exception e) {
            Toast.makeText(this, R.string.photo_permission_needed, Toast.LENGTH_SHORT).show();
        }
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
    }

    private void submit() {
        String name = textOf(binding.etName);
        String category = textOf(binding.etCategory);
        String color = textOf(binding.etColor);
        String description = textOf(binding.etDescription);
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
                    saveReport(name, category, color, description, question, answer, labels, dominantColor));
        } else {
            saveReport(name, category, color, description, question, answer, null, null);
        }
    }

    private void saveReport(String name, String category, String color, String description,
                            String question, String answer, List<String> labels, String dominantColor) {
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
        viewModel.submitReport(report, selectedPhoto);
    }

    private String textOf(android.widget.TextView input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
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
        if (analyzer != null) {
            analyzer.close();
        }
    }
}

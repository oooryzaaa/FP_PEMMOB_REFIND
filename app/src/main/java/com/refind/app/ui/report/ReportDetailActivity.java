package com.refind.app.ui.report;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;
import com.refind.app.R;
import com.refind.app.data.model.Report;
import com.refind.app.data.repository.ClaimRepository;
import com.refind.app.data.repository.ReportRepository;
import com.refind.app.databinding.ActivityReportDetailBinding;
import com.refind.app.sensor.BiometricHelper;
import com.refind.app.ui.claim.ClaimActivity;
import com.refind.app.ui.common.UiUtils;
import com.refind.app.util.Constants;
import com.refind.app.util.DateUtils;
import com.refind.app.util.RepositoryCallback;

import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.CopyrightOverlay;
import org.osmdroid.views.overlay.Marker;

public class ReportDetailActivity extends AppCompatActivity {

    private ActivityReportDetailBinding binding;
    private final ReportRepository reportRepository = new ReportRepository();
    private final ClaimRepository claimRepository = new ClaimRepository();
    private ListenerRegistration registration;
    private String reportId;
    private Report currentReport;
    private MapView mapView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityReportDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        reportId = getIntent().getStringExtra(Constants.EXTRA_REPORT_ID);
        if (reportId == null || reportId.isEmpty()) {
            finish();
            return;
        }

        mapView = binding.mapView;
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(false);
        mapView.setClickable(false);
        mapView.getController().setZoom(16.0);
        mapView.getOverlays().add(new CopyrightOverlay(this));

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnOpenMaps.setOnClickListener(v -> openMaps());
        binding.btnClaim.setOnClickListener(v -> {
            Intent intent = new Intent(this, ClaimActivity.class);
            intent.putExtra(Constants.EXTRA_REPORT_ID, reportId);
            startActivity(intent);
        });
        binding.btnHandover.setOnClickListener(v -> confirmHandover());
        binding.btnNotMine.setOnClickListener(v -> finish());

        registration = reportRepository.listenReport(reportId, new RepositoryCallback<Report>() {
            @Override
            public void onSuccess(Report data) {
                if (data == null) {
                    return;
                }
                currentReport = data;
                render(data);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(ReportDetailActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void render(Report report) {
        binding.tvName.setText(report.getItemName());
        UiUtils.applyReportBadge(binding.tvBadge, report.getType());
        binding.tvMeta.setText(UiUtils.reportMeta(report));
        binding.tvDescription.setText(report.getDescription());
        binding.tvLocation.setText(String.format(java.util.Locale.US,
                "%.5f, %.5f", report.getLatitude(), report.getLongitude()));
        binding.tvTime.setText(DateUtils.format(report.getOccurredAt()));

        if (report.getPhotoUrl() != null && !report.getPhotoUrl().isEmpty()) {
            Glide.with(this).load(report.getPhotoUrl()).centerCrop().into(binding.ivPhoto);
        }

        boolean mine = isMine(report);
        boolean found = Report.TYPE_FOUND.equals(report.getType());
        boolean returned = Report.STATUS_RETURNED.equals(report.getStatus());

        binding.cardMatch.setVisibility(
                Report.STATUS_MATCHED.equals(report.getStatus()) || Report.STATUS_CLAIMED.equals(report.getStatus())
                        ? View.VISIBLE : View.GONE);
        binding.tvMatchScore.setText("✓");

        boolean canClaim = !mine && found && !returned
                && (report.getStatus() == null || Report.STATUS_ACTIVE.equals(report.getStatus())
                || Report.STATUS_MATCHED.equals(report.getStatus()));
        binding.btnClaim.setVisibility(canClaim ? View.VISIBLE : View.GONE);
        binding.btnNotMine.setVisibility(canClaim ? View.VISIBLE : View.GONE);

        boolean canHandover = mine && found && Report.STATUS_CLAIMED.equals(report.getStatus());
        binding.btnHandover.setVisibility(canHandover ? View.VISIBLE : View.GONE);

        updateMap();
    }

    private boolean isMine(Report report) {
        FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        return user != null && user.getUid().equals(report.getReporterId());
    }

    private void updateMap() {
        if (mapView == null || currentReport == null) {
            return;
        }
        for (int i = mapView.getOverlays().size() - 1; i >= 0; i--) {
            if (mapView.getOverlays().get(i) instanceof Marker) {
                mapView.getOverlays().remove(i);
            }
        }
        GeoPoint position = new GeoPoint(currentReport.getLatitude(), currentReport.getLongitude());
        Marker marker = new Marker(mapView);
        marker.setPosition(position);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        marker.setTitle(currentReport.getItemName());
        mapView.getOverlays().add(marker);
        mapView.getController().setCenter(position);
        mapView.invalidate();
    }

    private void openMaps() {
        if (currentReport == null) {
            return;
        }
        try {
            Uri uri = Uri.parse("geo:" + currentReport.getLatitude() + "," + currentReport.getLongitude()
                    + "?q=" + currentReport.getLatitude() + "," + currentReport.getLongitude()
                    + "(" + Uri.encode(currentReport.getItemName()) + ")");
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (Exception e) {
            try {
                Uri web = Uri.parse("https://www.openstreetmap.org/?mlat="
                        + currentReport.getLatitude() + "&mlon=" + currentReport.getLongitude()
                        + "#map=17/" + currentReport.getLatitude() + "/" + currentReport.getLongitude());
                startActivity(new Intent(Intent.ACTION_VIEW, web));
            } catch (Exception ignored) {
                Toast.makeText(this, R.string.error_generic, Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void confirmHandover() {
        if (currentReport == null) {
            return;
        }
        if (BiometricHelper.canAuthenticate(this)) {
            BiometricHelper.show(this,
                    getString(R.string.fingerprint_title),
                    getString(R.string.fingerprint_subtitle),
                    new BiometricHelper.Callback() {
                        @Override
                        public void onSuccess() {
                            finishHandover();
                        }

                        @Override
                        public void onError(String message) {
                            Toast.makeText(ReportDetailActivity.this, message, Toast.LENGTH_SHORT).show();
                        }
                    });
        } else {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.fingerprint_title)
                    .setMessage(R.string.fingerprint_subtitle)
                    .setPositiveButton(android.R.string.ok, (dialog, which) -> finishHandover())
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        }
    }

    private void finishHandover() {
        claimRepository.completeHandoverByReport(reportId, new RepositoryCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                Toast.makeText(ReportDetailActivity.this,
                        R.string.handover_success, Toast.LENGTH_LONG).show();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(ReportDetailActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null) {
            binding.mapView.onResume();
        }
    }

    @Override
    protected void onPause() {
        if (binding != null) {
            binding.mapView.onPause();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (registration != null) {
            registration.remove();
        }
        if (binding != null) {
            binding.mapView.onDetach();
        }
        super.onDestroy();
    }
}

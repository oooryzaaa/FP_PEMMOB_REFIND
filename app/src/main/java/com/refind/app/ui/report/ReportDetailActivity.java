package com.refind.app.ui.report;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.chip.Chip;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;
import com.refind.app.R;
import com.refind.app.data.model.MatchCandidate;
import com.refind.app.data.model.Report;
import com.refind.app.data.repository.ClaimRepository;
import com.refind.app.data.repository.MatchRepository;
import com.refind.app.data.repository.ReportRepository;
import com.refind.app.databinding.ActivityReportDetailBinding;
import com.refind.app.ml.SimilarityScorer;
import com.refind.app.sensor.BiometricHelper;
import com.refind.app.ui.claim.ClaimActivity;
import com.refind.app.ui.common.UiUtils;
import com.refind.app.util.Constants;
import com.refind.app.util.DateUtils;
import com.refind.app.util.RepositoryCallback;

import java.util.List;

import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.CopyrightOverlay;
import org.osmdroid.views.overlay.Marker;

public class ReportDetailActivity extends AppCompatActivity {

    private ActivityReportDetailBinding binding;
    private final ReportRepository reportRepository = new ReportRepository();
    private final MatchRepository matchRepository = new MatchRepository();
    private final ClaimRepository claimRepository = new ClaimRepository();
    private ListenerRegistration registration;
    private ListenerRegistration matchRegistration;
    private String matchListenerType;
    private String reportId;
    private Report currentReport;
    private MatchCandidate currentMatch;
    private Report counterpartReport;
    private String loadedCounterpartId;
    /** Report whose "Lihat laporan" opened this screen; opening it again just goes back. */
    private String parentReportId;
    /** True when Kandidat cocok opened this screen; its match link then just goes back. */
    private boolean fromMatch;
    /** Found report the glossy "Ini barangku" claims, or null when claiming is not possible. */
    private String claimTargetId;
    private MapView mapView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityReportDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        reportId = getIntent().getStringExtra(Constants.EXTRA_REPORT_ID);
        parentReportId = getIntent().getStringExtra(Constants.EXTRA_PARENT_REPORT_ID);
        fromMatch = getIntent().getBooleanExtra(Constants.EXTRA_FROM_MATCH, false);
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
        binding.btnClaim.setOnClickListener(v -> openClaim());
        binding.btnFoundIt.setOnClickListener(v -> openFoundForm());
        binding.btnHandover.setOnClickListener(v -> confirmHandover());
        binding.btnNotMine.setOnClickListener(v -> rejectCurrentMatch());
        binding.btnOpenCounterpart.setOnClickListener(v -> openCounterpartReport());
        binding.btnWithdraw.setOnClickListener(v -> confirmWithdraw());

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
        UiUtils.applyStatusChip(binding.tvStatus, report.getStatus());
        binding.tvMeta.setText(UiUtils.reportMeta(report));
        binding.tvDescription.setText(report.getDescription());
        if (report.getAddress() != null && !report.getAddress().trim().isEmpty()) {
            binding.tvLocation.setText(report.getAddress().trim());
        } else {
            binding.tvLocation.setText(String.format(java.util.Locale.US,
                    "%.5f, %.5f", report.getLatitude(), report.getLongitude()));
        }
        binding.tvTime.setText(DateUtils.format(report.getOccurredAt()));

        if (report.getPhotoUrl() != null && !report.getPhotoUrl().isEmpty()) {
            Glide.with(this).load(report.getPhotoUrl()).centerCrop().into(binding.ivPhoto);
        }

        ensureMatchListener(report);
        loadCounterpartIfNeeded();
        renderMatchCard();
        renderActions();
        updateMap();
    }

    private static boolean isOpen(Report report) {
        String status = report.getStatus();
        return status == null || Report.STATUS_ACTIVE.equals(status)
                || Report.STATUS_MATCHED.equals(status);
    }

    /**
     * One place decides the sticky actions, so the owner can claim straight from their own lost
     * report (no hopping to the found report and back) and finished reports show what happened.
     */
    private void renderActions() {
        if (binding == null || currentReport == null) {
            return;
        }
        Report report = currentReport;
        boolean mine = isMine(report);
        boolean found = Report.TYPE_FOUND.equals(report.getType());
        boolean open = isOpen(report);

        claimTargetId = null;
        if (!mine && found && open) {
            claimTargetId = reportId;
        } else if (mine && !found && open && currentMatch != null && counterpartReport != null
                && Report.TYPE_FOUND.equals(counterpartReport.getType())
                && isOpen(counterpartReport)
                && !isMine(counterpartReport)) {
            claimTargetId = counterpartReport.getId();
        }
        boolean canClaim = claimTargetId != null;
        binding.btnClaim.setVisibility(canClaim ? View.VISIBLE : View.GONE);
        // Only a real candidate can be dismissed; browsing someone's found item has none.
        binding.btnNotMine.setVisibility(canClaim && currentMatch != null ? View.VISIBLE : View.GONE);

        // Someone else's open lost report: the viewer is a possible finder, not a claimant.
        boolean alreadyAnswered = currentMatch != null;
        boolean canReportFound = !mine && !found && open && !alreadyAnswered;
        binding.btnFoundIt.setVisibility(canReportFound ? View.VISIBLE : View.GONE);

        boolean canHandover = mine && found && Report.STATUS_CLAIMED.equals(report.getStatus());
        binding.btnHandover.setVisibility(canHandover ? View.VISIBLE : View.GONE);
        binding.layoutClaimActions.setVisibility(
                canClaim || canReportFound || canHandover ? View.VISIBLE : View.GONE);

        binding.btnWithdraw.setVisibility(mine && open ? View.VISIBLE : View.GONE);

        int note = 0;
        if (!mine && !found && open && alreadyAnswered) {
            note = R.string.found_it_note;
        } else if (Report.STATUS_CLOSED.equals(report.getStatus())
                || Report.STATUS_CANCELLED.equals(report.getStatus())) {
            note = R.string.report_closed_note;
        } else if (Report.STATUS_RETURNED.equals(report.getStatus())) {
            note = R.string.report_returned_note;
        } else if (Report.STATUS_CLAIMED.equals(report.getStatus())) {
            note = canHandover ? R.string.claim_waiting_handover : R.string.claim_in_progress_note;
        }
        if (note != 0) {
            binding.tvStatusNote.setText(note);
            binding.tvStatusNote.setVisibility(View.VISIBLE);
        } else {
            binding.tvStatusNote.setVisibility(View.GONE);
        }
    }

    private void openClaim() {
        if (claimTargetId == null) {
            return;
        }
        Intent intent = new Intent(this, ClaimActivity.class);
        intent.putExtra(Constants.EXTRA_REPORT_ID, claimTargetId);
        if (currentMatch != null && currentMatch.getId() != null
                && claimTargetId.equals(currentMatch.getFoundReportId())) {
            // Lets approval/handover close the owner's lost report and accept this match.
            intent.putExtra(Constants.EXTRA_MATCH_ID, currentMatch.getId());
        }
        startActivity(intent);
    }

    /** Found-report form tied to this lost report, prefilled so the finder only adds proof. */
    private void openFoundForm() {
        if (currentReport == null) {
            return;
        }
        Intent intent = new Intent(this, ReportFormActivity.class);
        intent.putExtra(Constants.EXTRA_REPORT_TYPE, Report.TYPE_FOUND);
        intent.putExtra(Constants.EXTRA_TARGET_LOST_ID, reportId);
        startActivity(intent);
    }

    private void confirmWithdraw() {
        if (currentReport == null) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.withdraw_title)
                .setMessage(R.string.withdraw_message)
                .setPositiveButton(R.string.withdraw_confirm, (dialog, which) -> withdraw())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void withdraw() {
        FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || currentReport == null) {
            return;
        }
        binding.btnWithdraw.setEnabled(false);
        reportRepository.withdrawReport(currentReport, user.getUid(), new RepositoryCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                Toast.makeText(ReportDetailActivity.this, R.string.withdraw_success,
                        Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onError(String message) {
                binding.btnWithdraw.setEnabled(true);
                Toast.makeText(ReportDetailActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void ensureMatchListener(Report report) {
        if (Report.STATUS_CLOSED.equals(report.getStatus())
                || Report.STATUS_CANCELLED.equals(report.getStatus())) {
            if (matchRegistration != null) {
                matchRegistration.remove();
                matchRegistration = null;
            }
            matchListenerType = null;
            currentMatch = null;
            counterpartReport = null;
            loadedCounterpartId = null;
            return;
        }
        String type = report.getType();
        if (type == null || type.equals(matchListenerType)) {
            return;
        }
        if (matchRegistration != null) {
            matchRegistration.remove();
        }
        FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            return;
        }
        matchListenerType = type;
        matchRegistration = matchRepository.listenBestMatchForReport(
                reportId, type, user.getUid(), new RepositoryCallback<MatchCandidate>() {
                    @Override
                    public void onSuccess(MatchCandidate data) {
                        currentMatch = data;
                        loadCounterpartIfNeeded();
                        renderMatchCard();
                        renderActions();
                    }

                    @Override
                    public void onError(String message) {
                        renderMatchCard();
                    }
                });
    }

    private void loadCounterpartIfNeeded() {
        if (currentMatch == null || currentReport == null) {
            counterpartReport = null;
            loadedCounterpartId = null;
            return;
        }
        String targetId = Report.TYPE_LOST.equals(currentReport.getType())
                ? currentMatch.getFoundReportId()
                : currentMatch.getLostReportId();
        if (targetId == null || targetId.isEmpty()) {
            counterpartReport = null;
            loadedCounterpartId = null;
            return;
        }
        if (targetId.equals(loadedCounterpartId)) {
            return;
        }
        loadedCounterpartId = targetId;
        reportRepository.getReport(targetId, new RepositoryCallback<Report>() {
            @Override
            public void onSuccess(Report data) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                counterpartReport = data;
                renderMatchCard();
                renderActions();
                updateMap();
            }

            @Override
            public void onError(String message) {
                // Keep stored score from MatchCandidate even if counterpart fetch fails.
            }
        });
    }

    private void renderMatchCard() {
        if (binding == null || currentReport == null) {
            return;
        }
        if (Report.STATUS_CLOSED.equals(currentReport.getStatus())
                || Report.STATUS_CANCELLED.equals(currentReport.getStatus())) {
            binding.cardMatch.setVisibility(View.GONE);
            return;
        }
        boolean statusMatched = Report.STATUS_MATCHED.equals(currentReport.getStatus())
                || Report.STATUS_CLAIMED.equals(currentReport.getStatus());
        if (currentMatch == null && !statusMatched) {
            binding.cardMatch.setVisibility(View.GONE);
            return;
        }
        binding.cardMatch.setVisibility(View.VISIBLE);

        SimilarityScorer.MatchAnalysis analysis = (counterpartReport != null)
                ? SimilarityScorer.analyze(currentReport, counterpartReport)
                : null;

        int percent;
        if (currentMatch != null && currentMatch.getScore() > 0) {
            percent = Math.max(0, Math.min(100, (int) Math.round(currentMatch.getScore() * 100.0)));
        } else if (analysis != null) {
            percent = analysis.getScorePercent();
        } else {
            percent = 0;
        }

        binding.tvMatchScore.setText(percent > 0
                ? getString(R.string.match_percent, percent)
                : "✓");

        if (analysis != null && !analysis.hasPhotos()) {
            binding.tvMatchSubtitle.setText(R.string.match_subtitle_no_photo);
        } else {
            binding.tvMatchSubtitle.setText(R.string.match_subtitle_details);
        }

        binding.chipGroupReasons.removeAllViews();
        if (analysis != null && !analysis.getReasons().isEmpty()) {
            binding.chipGroupReasons.setVisibility(View.VISIBLE);
            List<String> reasons = analysis.getReasons();
            for (String reason : reasons) {
                Chip chip = (Chip) getLayoutInflater().inflate(
                        R.layout.item_reason_chip, binding.chipGroupReasons, false);
                chip.setText(reason);
                binding.chipGroupReasons.addView(chip);
            }
        } else {
            binding.chipGroupReasons.setVisibility(View.GONE);
        }

        if (currentMatch != null) {
            String targetId = Report.TYPE_LOST.equals(currentReport.getType())
                    ? currentMatch.getFoundReportId()
                    : currentMatch.getLostReportId();
            if (targetId != null && !targetId.isEmpty() && !targetId.equals(reportId)) {
                binding.layoutCounterpart.setVisibility(View.VISIBLE);
                binding.tvCounterpartLabel.setText(Report.TYPE_LOST.equals(currentReport.getType())
                        ? R.string.match_counterpart_found
                        : R.string.match_counterpart_lost);
                String name = counterpartReport != null && counterpartReport.getItemName() != null
                        ? counterpartReport.getItemName()
                        : currentMatch.getItemName();
                binding.tvCounterpartName.setText(name != null ? name : getString(R.string.detail_title));
            } else {
                binding.layoutCounterpart.setVisibility(View.GONE);
            }
        } else {
            binding.layoutCounterpart.setVisibility(View.GONE);
        }
    }

    private void openCounterpartReport() {
        if (currentMatch == null || currentReport == null) {
            return;
        }
        String targetId = Report.TYPE_LOST.equals(currentReport.getType())
                ? currentMatch.getFoundReportId()
                : currentMatch.getLostReportId();
        if (targetId == null || targetId.isEmpty() || targetId.equals(reportId)) {
            return;
        }
        if (fromMatch || targetId.equals(parentReportId)) {
            // Opened from Kandidat cocok (or from that report): go back instead of stacking
            // detail -> candidate -> detail -> ... screens.
            finish();
            return;
        }
        Intent intent = new Intent(this, MatchDetailActivity.class);
        intent.putExtra(Constants.EXTRA_MATCH_ID, currentMatch.getId());
        intent.putExtra(Constants.EXTRA_PARENT_REPORT_ID, reportId);
        startActivity(intent);
    }

    private void rejectCurrentMatch() {
        if (currentMatch != null && currentMatch.getId() != null) {
            matchRepository.updateStatus(currentMatch.getId(), MatchCandidate.STATUS_REJECTED,
                    new RepositoryCallback<Void>() {
                        @Override
                        public void onSuccess(Void data) {
                            Toast.makeText(ReportDetailActivity.this,
                                    R.string.match_rejected_toast, Toast.LENGTH_SHORT).show();
                            finish();
                        }

                        @Override
                        public void onError(String message) {
                            finish();
                        }
                    });
        } else {
            finish();
        }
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
        marker.setIcon(androidx.core.content.ContextCompat.getDrawable(this, pinFor(currentReport)));
        marker.setPosition(position);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        marker.setTitle(currentReport.getItemName());
        mapView.getOverlays().add(marker);

        if (counterpartReport != null
                && counterpartReport.getLatitude() != 0
                && counterpartReport.getLongitude() != 0) {
            GeoPoint otherPos = new GeoPoint(
                    counterpartReport.getLatitude(), counterpartReport.getLongitude());
            Marker otherMarker = new Marker(mapView);
            otherMarker.setIcon(androidx.core.content.ContextCompat.getDrawable(this,
                    pinFor(counterpartReport)));
            otherMarker.setPosition(otherPos);
            otherMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            otherMarker.setTitle(counterpartReport.getItemName());
            mapView.getOverlays().add(otherMarker);
        }

        mapView.getController().setCenter(position);
        mapView.invalidate();
    }

    private static int pinFor(Report report) {
        return Report.TYPE_LOST.equals(report.getType())
                ? R.drawable.ic_pin_lost : R.drawable.ic_pin_found;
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
        FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            return;
        }
        claimRepository.completeHandoverByReport(reportId, user.getUid(), new RepositoryCallback<Void>() {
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
        if (matchRegistration != null) {
            matchRegistration.remove();
        }
        if (binding != null) {
            binding.mapView.onDetach();
        }
        super.onDestroy();
    }
}

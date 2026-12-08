package com.refind.app.ui.report;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.chip.Chip;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;
import com.refind.app.R;
import com.refind.app.data.model.MatchCandidate;
import com.refind.app.data.model.Report;
import com.refind.app.data.repository.ClaimRepository;
import com.refind.app.data.repository.MatchRepository;
import com.refind.app.data.repository.ReportRepository;
import com.refind.app.databinding.ActivityMatchDetailBinding;
import com.refind.app.databinding.ItemMatchCompareBinding;
import com.refind.app.ml.SimilarityScorer;
import com.refind.app.sensor.BiometricHelper;
import com.refind.app.ui.claim.ClaimActivity;
import com.refind.app.ui.common.UiUtils;
import com.refind.app.util.Constants;
import com.refind.app.util.DateUtils;
import com.refind.app.util.RepositoryCallback;

import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.CopyrightOverlay;
import org.osmdroid.views.overlay.Marker;

import java.util.Arrays;

/**
 * "Kandidat cocok": the whole AI match on one screen for whoever opens it. The owner sees their
 * lost report next to the found item and can claim or reject; the finder sees the same pair,
 * can reject a wrong match, and confirms the handover once the owner's claim is approved.
 *
 * Opened with {@link Constants#EXTRA_MATCH_ID}, or with {@link Constants#EXTRA_REPORT_ID} from a
 * notification (either side of the match). Report cards open the report detail flagged with
 * {@link Constants#EXTRA_FROM_MATCH}, whose match link then just comes back here: no loops.
 */
public class MatchDetailActivity extends AppCompatActivity {

    private ActivityMatchDetailBinding binding;
    private final MatchRepository matchRepository = new MatchRepository();
    private final ReportRepository reportRepository = new ReportRepository();
    private final ClaimRepository claimRepository = new ClaimRepository();

    private ListenerRegistration matchRegistration;
    private ListenerRegistration lostRegistration;
    private ListenerRegistration foundRegistration;
    private String uid;
    private String parentReportId;
    private MatchCandidate match;
    private Report lostReport;
    private Report foundReport;
    private String listenedLostId;
    private String listenedFoundId;
    private boolean resolvedOnce;
    /** Wrong claim answers this user already used on the found report (owner only). */
    private int failedAttempts;
    private String attemptsLoadedFor;
    private MapView mapView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMatchDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.btnBack.setOnClickListener(v -> finish());

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String matchId = getIntent().getStringExtra(Constants.EXTRA_MATCH_ID);
        String reportId = getIntent().getStringExtra(Constants.EXTRA_REPORT_ID);
        parentReportId = getIntent().getStringExtra(Constants.EXTRA_PARENT_REPORT_ID);
        if (user == null || (isEmpty(matchId) && isEmpty(reportId))) {
            finish();
            return;
        }
        uid = user.getUid();

        mapView = binding.mapView;
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(false);
        mapView.setClickable(false);
        mapView.getController().setZoom(16.0);
        mapView.getOverlays().add(new CopyrightOverlay(this));

        if (!isEmpty(matchId)) {
            listenMatchById(matchId);
        } else {
            resolveFromReport(reportId);
        }
    }

    // region Loading

    private void listenMatchById(String matchId) {
        matchRegistration = matchRepository.listenMatch(matchId, new RepositoryCallback<MatchCandidate>() {
            @Override
            public void onSuccess(MatchCandidate data) {
                onMatch(data);
            }

            @Override
            public void onError(String message) {
                showUnavailable();
            }
        });
    }

    /**
     * Notifications carry a report id (the other side's report for match alerts). Find the
     * match this user takes part in; when there is none (e.g. an NFC alert) show the report.
     */
    private void resolveFromReport(String reportId) {
        reportRepository.getReport(reportId, new RepositoryCallback<Report>() {
            @Override
            public void onSuccess(Report data) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (data == null) {
                    showUnavailable();
                    return;
                }
                matchRegistration = matchRepository.listenBestMatchForReport(reportId, data.getType(), uid,
                        new RepositoryCallback<MatchCandidate>() {
                            @Override
                            public void onSuccess(MatchCandidate found) {
                                if (found == null && !resolvedOnce) {
                                    openReport(reportId);
                                    finish();
                                    return;
                                }
                                onMatch(found);
                            }

                            @Override
                            public void onError(String message) {
                                openReport(reportId);
                                finish();
                            }
                        });
            }

            @Override
            public void onError(String message) {
                showUnavailable();
            }
        });
    }

    private void onMatch(@Nullable MatchCandidate data) {
        if (data == null) {
            if (match == null) {
                showUnavailable();
            }
            // A rejected match drops out of the "best match" query: keep the last state shown.
            return;
        }
        resolvedOnce = true;
        match = data;
        loadFailedAttempts(data.getFoundReportId());
        listenLost(data.getLostReportId());
        listenFound(data.getFoundReportId());
        render();
    }

    private void loadFailedAttempts(String foundReportId) {
        if (isEmpty(foundReportId) || foundReportId.equals(attemptsLoadedFor)) {
            return;
        }
        attemptsLoadedFor = foundReportId;
        int local = com.refind.app.ui.claim.ClaimViewModel.localFailedAttempts(this, foundReportId, uid);
        failedAttempts = local;
        claimRepository.getFailedAttempts(foundReportId, uid, new RepositoryCallback<Integer>() {
            @Override
            public void onSuccess(Integer remote) {
                failedAttempts = Math.max(local, remote == null ? 0 : remote);
                render();
            }

            @Override
            public void onError(String message) {
            }
        });
    }

    private void listenLost(String id) {
        if (isEmpty(id) || id.equals(listenedLostId)) {
            return;
        }
        listenedLostId = id;
        if (lostRegistration != null) {
            lostRegistration.remove();
        }
        lostRegistration = reportRepository.listenReport(id, new RepositoryCallback<Report>() {
            @Override
            public void onSuccess(Report data) {
                lostReport = data;
                render();
            }

            @Override
            public void onError(String message) {
                render();
            }
        });
    }

    private void listenFound(String id) {
        if (isEmpty(id) || id.equals(listenedFoundId)) {
            return;
        }
        listenedFoundId = id;
        if (foundRegistration != null) {
            foundRegistration.remove();
        }
        foundRegistration = reportRepository.listenReport(id, new RepositoryCallback<Report>() {
            @Override
            public void onSuccess(Report data) {
                foundReport = data;
                render();
            }

            @Override
            public void onError(String message) {
                render();
            }
        });
    }

    // endregion

    // region Rendering

    private void render() {
        if (binding == null || match == null || lostReport == null || foundReport == null) {
            return;
        }
        binding.progress.setVisibility(View.GONE);
        binding.tvEmpty.setVisibility(View.GONE);
        binding.scrollContent.setVisibility(View.VISIBLE);

        boolean owner = uid.equals(match.getOwnerId());
        SimilarityScorer.MatchAnalysis analysis = SimilarityScorer.analyze(lostReport, foundReport);

        int percent = match.getScore() > 0
                ? Math.max(0, Math.min(100, (int) Math.round(match.getScore() * 100.0)))
                : analysis.getScorePercent();
        binding.tvScore.setText(getString(R.string.match_percent, percent));
        binding.tvScoreSubtitle.setText(analysis.hasPhotos()
                ? R.string.match_subtitle_details
                : R.string.match_subtitle_no_photo);
        binding.chipGroupReasons.removeAllViews();
        for (String reason : analysis.getReasons()) {
            Chip chip = (Chip) getLayoutInflater().inflate(
                    R.layout.item_reason_chip, binding.chipGroupReasons, false);
            chip.setText(reason);
            binding.chipGroupReasons.addView(chip);
        }
        binding.chipGroupReasons.setVisibility(
                analysis.getReasons().isEmpty() ? View.GONE : View.VISIBLE);

        bindCompare(binding.cardLost, lostReport, listenedLostId,
                owner ? R.string.match_role_your_lost : R.string.match_role_lost);
        bindCompare(binding.cardFound, foundReport, listenedFoundId,
                owner ? R.string.match_role_found : R.string.match_role_your_found);

        double km = SimilarityScorer.haversineKm(lostReport.getLatitude(), lostReport.getLongitude(),
                foundReport.getLatitude(), foundReport.getLongitude());
        binding.tvDistance.setText(SimilarityScorer.formatDistance(km));
        updateMap();

        binding.tvParty.setText(owner ? R.string.match_party_finder : R.string.match_party_owner);
        UiUtils.applyStatusChip(binding.tvStatus, displayStatus());

        renderState(owner);
    }

    /** Status of the pair as a whole: withdrawn wins, then the found report's progress. */
    private String displayStatus() {
        if (Report.STATUS_CLOSED.equals(lostReport.getStatus())
                || Report.STATUS_CLOSED.equals(foundReport.getStatus())) {
            return Report.STATUS_CLOSED;
        }
        String status = foundReport.getStatus();
        if (Report.STATUS_CLAIMED.equals(status) || Report.STATUS_RETURNED.equals(status)) {
            return status;
        }
        return Report.STATUS_MATCHED;
    }

    private void renderState(boolean owner) {
        String status = displayStatus();
        boolean rejected = MatchCandidate.STATUS_REJECTED.equals(match.getStatus());
        int note;
        boolean showSecondary = false;
        boolean showPrimary = false;

        if (Report.STATUS_RETURNED.equals(status)) {
            note = R.string.match_note_returned;
        } else if (Report.STATUS_CLOSED.equals(status)) {
            note = R.string.match_note_closed;
        } else if (rejected) {
            note = R.string.match_note_rejected;
        } else if (Report.STATUS_CLAIMED.equals(status)) {
            note = owner ? R.string.match_note_owner_claimed : R.string.match_note_finder_claimed;
            if (!owner) {
                showPrimary = true;
                binding.btnPrimary.setText(R.string.confirm_handover);
                binding.btnPrimary.setIconResource(R.drawable.ic_fingerprint);
                binding.btnPrimary.setOnClickListener(v -> confirmHandover());
            }
        } else if (owner && failedAttempts >= com.refind.app.ui.claim.ClaimViewModel.MAX_ATTEMPTS) {
            // Out of verification attempts: no way to claim, only to dismiss the candidate.
            note = R.string.claim_rejected;
            showSecondary = true;
            binding.btnSecondary.setText(R.string.not_mine);
        } else if (owner) {
            note = R.string.match_note_owner;
            showSecondary = true;
            showPrimary = true;
            binding.btnSecondary.setText(R.string.not_mine);
            binding.btnPrimary.setText(R.string.this_is_mine);
            binding.btnPrimary.setIcon(null);
            binding.btnPrimary.setOnClickListener(v -> openClaim());
        } else {
            note = R.string.match_note_finder_wait;
            showSecondary = true;
            binding.btnSecondary.setText(R.string.match_not_same);
        }
        if (showSecondary) {
            binding.btnSecondary.setOnClickListener(v -> rejectMatch(owner));
        }
        binding.tvNote.setText(note);
        // Clock while someone still has to act, check once the pair is settled.
        boolean settled = note == R.string.match_note_returned
                || note == R.string.match_note_closed
                || note == R.string.match_note_rejected
                || note == R.string.claim_rejected;
        binding.tvNote.setCompoundDrawablesRelativeWithIntrinsicBounds(
                settled ? R.drawable.ic_check : R.drawable.ic_clock, 0, 0, 0);
        androidx.core.widget.TextViewCompat.setCompoundDrawableTintList(binding.tvNote,
                android.content.res.ColorStateList.valueOf(
                        androidx.core.content.ContextCompat.getColor(this, R.color.text)));
        binding.btnSecondary.setVisibility(showSecondary ? View.VISIBLE : View.GONE);
        binding.btnPrimary.setVisibility(showPrimary ? View.VISIBLE : View.GONE);
        binding.layoutActions.setVisibility(showSecondary || showPrimary ? View.VISIBLE : View.GONE);
    }

    /** {@code reportId} comes from the match: snapshot-mapped reports may not carry their id. */
    private void bindCompare(ItemMatchCompareBinding card, Report report, String reportId, int roleRes) {
        card.tvRole.setText(roleRes);
        card.tvName.setText(report.getItemName());
        String address = report.getAddress();
        if (address != null && !address.trim().isEmpty()) {
            card.tvPlace.setText(address.trim());
            card.tvPlace.setVisibility(View.VISIBLE);
        } else {
            card.tvPlace.setVisibility(View.GONE);
        }
        long when = report.getOccurredAt() > 0 ? report.getOccurredAt() : report.getCreatedAt();
        card.tvTime.setText(DateUtils.relative(when));
        if (!isEmpty(report.getPhotoUrl())) {
            card.ivPhoto.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Glide.with(this).load(report.getPhotoUrl()).centerCrop().into(card.ivPhoto);
        } else {
            card.ivPhoto.setScaleType(ImageView.ScaleType.CENTER);
            card.ivPhoto.setImageResource(R.drawable.ic_gallery_muted);
        }
        card.getRoot().setOnClickListener(v -> {
            if (reportId != null && reportId.equals(parentReportId)) {
                finish();
            } else {
                openReport(reportId);
            }
        });
    }

    private void updateMap() {
        for (int i = mapView.getOverlays().size() - 1; i >= 0; i--) {
            if (mapView.getOverlays().get(i) instanceof Marker) {
                mapView.getOverlays().remove(i);
            }
        }
        GeoPoint lost = new GeoPoint(lostReport.getLatitude(), lostReport.getLongitude());
        GeoPoint found = new GeoPoint(foundReport.getLatitude(), foundReport.getLongitude());
        addMarker(lost, getString(R.string.match_legend_lost), R.drawable.ic_pin_lost);
        addMarker(found, getString(R.string.match_legend_found), R.drawable.ic_pin_found);
        mapView.post(() -> {
            if (binding == null) {
                return;
            }
            if (lost.distanceToAsDouble(found) < 30) {
                mapView.getController().setZoom(17.0);
                mapView.getController().setCenter(lost);
            } else {
                BoundingBox box = BoundingBox.fromGeoPointsSafe(Arrays.asList(lost, found));
                mapView.zoomToBoundingBox(box.increaseByScale(1.6f), false);
            }
        });
        mapView.invalidate();
    }

    private void addMarker(GeoPoint point, String title, int iconRes) {
        Marker marker = new Marker(mapView);
        marker.setIcon(androidx.core.content.ContextCompat.getDrawable(this, iconRes));
        marker.setPosition(point);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        marker.setTitle(title);
        mapView.getOverlays().add(marker);
    }

    private void showUnavailable() {
        if (binding == null) {
            return;
        }
        binding.progress.setVisibility(View.GONE);
        binding.scrollContent.setVisibility(View.INVISIBLE);
        binding.layoutActions.setVisibility(View.GONE);
        binding.tvEmpty.setVisibility(View.VISIBLE);
    }

    // endregion

    // region Actions

    private void openReport(String reportId) {
        if (isEmpty(reportId)) {
            return;
        }
        Intent intent = new Intent(this, ReportDetailActivity.class);
        intent.putExtra(Constants.EXTRA_REPORT_ID, reportId);
        intent.putExtra(Constants.EXTRA_FROM_MATCH, true);
        startActivity(intent);
    }

    private void openClaim() {
        Intent intent = new Intent(this, ClaimActivity.class);
        intent.putExtra(Constants.EXTRA_REPORT_ID, match.getFoundReportId());
        intent.putExtra(Constants.EXTRA_MATCH_ID, match.getId());
        startActivity(intent);
    }

    private void rejectMatch(boolean owner) {
        binding.btnSecondary.setEnabled(false);
        matchRepository.updateStatus(match.getId(), MatchCandidate.STATUS_REJECTED,
                new RepositoryCallback<Void>() {
                    @Override
                    public void onSuccess(Void data) {
                        Toast.makeText(MatchDetailActivity.this, owner
                                        ? R.string.match_rejected_toast
                                        : R.string.match_rejected_finder_toast,
                                Toast.LENGTH_SHORT).show();
                        finish();
                    }

                    @Override
                    public void onError(String message) {
                        binding.btnSecondary.setEnabled(true);
                        Toast.makeText(MatchDetailActivity.this, message, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void confirmHandover() {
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
                            Toast.makeText(MatchDetailActivity.this, message, Toast.LENGTH_SHORT).show();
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
        binding.btnPrimary.setEnabled(false);
        claimRepository.completeHandoverByReport(match.getFoundReportId(), uid,
                new RepositoryCallback<Void>() {
                    @Override
                    public void onSuccess(Void data) {
                        binding.btnPrimary.setEnabled(true);
                        Toast.makeText(MatchDetailActivity.this,
                                R.string.handover_success, Toast.LENGTH_LONG).show();
                    }

                    @Override
                    public void onError(String message) {
                        binding.btnPrimary.setEnabled(true);
                        Toast.makeText(MatchDetailActivity.this, message, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    // endregion

    private static boolean isEmpty(String value) {
        return value == null || value.isEmpty();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) {
            mapView.onResume();
        }
        if (match != null) {
            // Back from the claim screen: the attempts may have run out meanwhile.
            attemptsLoadedFor = null;
            loadFailedAttempts(match.getFoundReportId());
            render();
        }
    }

    @Override
    protected void onPause() {
        if (mapView != null) {
            mapView.onPause();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (matchRegistration != null) {
            matchRegistration.remove();
        }
        if (lostRegistration != null) {
            lostRegistration.remove();
        }
        if (foundRegistration != null) {
            foundRegistration.remove();
        }
        if (mapView != null) {
            mapView.onDetach();
        }
        super.onDestroy();
    }
}

package com.refind.app.data.repository;

import android.graphics.Bitmap;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;
import com.refind.app.data.model.AppNotification;
import com.refind.app.data.model.Item;
import com.refind.app.data.model.MatchCandidate;
import com.refind.app.data.model.Report;
import com.refind.app.ml.SimilarityScorer;
import com.refind.app.util.AnswerNormalizer;
import com.refind.app.util.Constants;
import com.refind.app.util.RepositoryCallback;
import com.refind.app.util.StorageUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReportRepository {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final NotificationRepository notificationRepository = new NotificationRepository();
    private final ItemRepository itemRepository = new ItemRepository();

    public void createReport(Report report, Bitmap photo, RepositoryCallback<Report> callback) {
        if (photo != null) {
            String path = "reports/" + report.getReporterId() + "/" + System.currentTimeMillis() + ".jpg";
            StorageUtils.uploadBitmap(path, photo, new RepositoryCallback<String>() {
                @Override
                public void onSuccess(String data) {
                    report.setPhotoUrl(data);
                    saveReport(report, callback);
                }

                @Override
                public void onError(String message) {
                    // Non-fatal: keep the report (and its ML Kit labels) without photoUrl.
                    report.setPhotoUploadFailed(true);
                    saveReport(report, callback);
                }
            });
        } else {
            saveReport(report, callback);
        }
    }

    private void saveReport(Report report, RepositoryCallback<Report> callback) {
        DocumentReference reference = db.collection(Constants.COLLECTION_REPORTS).document();
        report.setId(reference.getId());
        if (report.getCreatedAt() == 0) {
            report.setCreatedAt(System.currentTimeMillis());
        }
        if (report.getStatus() == null) {
            report.setStatus(Report.STATUS_ACTIVE);
        }
        WriteBatch batch = db.batch();
        batch.set(reference, report);
        String answer = AnswerNormalizer.normalize(report.getVerificationAnswer());
        if (Report.TYPE_FOUND.equals(report.getType()) && !answer.isEmpty()) {
            // The answer lives in a reporter-only subdoc, written atomically with the report.
            Map<String, Object> verification = new HashMap<>();
            verification.put("answer", answer);
            batch.set(reference.collection(Constants.SUBCOLLECTION_PRIVATE)
                    .document(Constants.DOC_VERIFICATION), verification);
        }
        batch.commit()
                .addOnSuccessListener(unused -> {
                    runMatching(report);
                    notifyNfcOwner(report);
                    callback.onSuccess(report);
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    private void notifyNfcOwner(Report report) {
        if (!Report.TYPE_FOUND.equals(report.getType())
                || report.getNfcTagId() == null
                || report.getNfcTagId().isEmpty()) {
            return;
        }
        itemRepository.getItemByNfcTag(report.getNfcTagId(), new RepositoryCallback<Item>() {
            @Override
            public void onSuccess(Item data) {
                if (data == null || data.getOwnerId() == null) {
                    return;
                }
                notificationRepository.push(
                        data.getOwnerId(),
                        "NFC tag dipindai",
                        data.getName() + " dipindai oleh penemu. Cek laporan temuan terbaru.",
                        AppNotification.TYPE_MATCH,
                        report.getId());
            }

            @Override
            public void onError(String message) {
            }
        });
    }

    private void runMatching(Report report) {
        String oppositeType = Report.TYPE_LOST.equals(report.getType()) ? Report.TYPE_FOUND : Report.TYPE_LOST;
        db.collection(Constants.COLLECTION_REPORTS)
                // Open reports only, MATCHED included: a lost report that already has one
                // candidate must still meet a better found report posted later. The type is
                // filtered on the client so only the single-field status index is needed.
                .whereIn("status", java.util.Arrays.asList(Report.STATUS_ACTIVE, Report.STATUS_MATCHED))
                .limit(100)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<Report> candidates = new ArrayList<>();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        Report candidate = document.toObject(Report.class);
                        if (candidate == null) {
                            continue;
                        }
                        if (candidate.getId() == null) {
                            candidate.setId(document.getId());
                        }
                        if (!oppositeType.equals(candidate.getType())) {
                            continue;
                        }
                        if (report.getReporterId() != null && report.getReporterId().equals(candidate.getReporterId())) {
                            continue;
                        }
                        candidates.add(candidate);
                    }
                    Collections.sort(candidates, (a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));

                    Report best = null;
                    double bestScore = 0;
                    int checked = 0;
                    for (Report candidate : candidates) {
                        if (checked >= 20) {
                            break;
                        }
                        checked++;
                        double score = SimilarityScorer.score(report, candidate);
                        if (score > bestScore) {
                            bestScore = score;
                            best = candidate;
                        }
                    }
                    if (best != null && bestScore >= Constants.MATCH_THRESHOLD) {
                        createMatch(report, best, bestScore);
                    }
                });
    }

    private void createMatch(Report newest, Report candidate, double score) {
        Report lost = Report.TYPE_LOST.equals(newest.getType()) ? newest : candidate;
        Report found = Report.TYPE_FOUND.equals(newest.getType()) ? newest : candidate;

        MatchCandidate match = new MatchCandidate();
        match.setLostReportId(lost.getId());
        match.setFoundReportId(found.getId());
        match.setOwnerId(lost.getReporterId());
        match.setFinderId(found.getReporterId());
        match.setItemName(found.getItemName());
        match.setPhotoUrl(found.getPhotoUrl());
        match.setScore(score);
        match.setStatus(MatchCandidate.STATUS_NEW);
        match.setCreatedAt(System.currentTimeMillis());

        DocumentReference reference = db.collection(Constants.COLLECTION_MATCHES).document();
        match.setId(reference.getId());
        reference.set(match);

        // Both sides now have a candidate, so both show "Ada kandidat".
        db.collection(Constants.COLLECTION_REPORTS).document(newest.getId())
                .update("status", Report.STATUS_MATCHED);
        if (Report.STATUS_ACTIVE.equals(candidate.getStatus())) {
            db.collection(Constants.COLLECTION_REPORTS).document(candidate.getId())
                    .update("status", Report.STATUS_MATCHED);
        }

        int percent = (int) Math.round(score * 100);
        notificationRepository.push(
                lost.getReporterId(),
                "Kandidat match " + percent + "%",
                found.getItemName() + " ditemukan di sekitar lokasi laporanmu. Buka untuk melihat detail.",
                AppNotification.TYPE_MATCH,
                found.getId());
        notificationRepository.push(
                found.getReporterId(),
                "Laporan temuan berpotensi cocok",
                "Ada laporan kehilangan yang mirip dengan " + found.getItemName() + " yang kamu temukan.",
                AppNotification.TYPE_MATCH,
                lost.getId());
    }

    /**
     * Open reports (ACTIVE or MATCHED) for the Laporan tab and the map. MATCHED stays visible:
     * a report with a candidate is still unresolved, and hiding it made the candidate vanish
     * from the list right when the owner went looking for it. The type filter runs on the
     * client so the query needs only the single-field status index.
     */
    public ListenerRegistration listenActiveReports(String type, RepositoryCallback<List<Report>> callback) {
        boolean filterType = type != null && !type.isEmpty() && !"ALL".equals(type);
        Query query = db.collection(Constants.COLLECTION_REPORTS)
                .whereIn("status", java.util.Arrays.asList(Report.STATUS_ACTIVE, Report.STATUS_MATCHED));
        return query.addSnapshotListener((snapshot, error) -> {
            if (error != null) {
                callback.onError(error.getMessage());
                return;
            }
            List<Report> reports = new ArrayList<>();
            if (snapshot != null) {
                for (DocumentSnapshot document : snapshot.getDocuments()) {
                    Report report = document.toObject(Report.class);
                    if (report != null) {
                        if (report.getId() == null) {
                            report.setId(document.getId());
                        }
                        if (filterType && !type.equals(report.getType())) {
                            continue;
                        }
                        reports.add(report);
                    }
                }
            }
            Collections.sort(reports, (a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
            callback.onSuccess(reports);
        });
    }

    public ListenerRegistration listenMyReports(String uid, int limit, RepositoryCallback<List<Report>> callback) {
        Query query = db.collection(Constants.COLLECTION_REPORTS)
                .whereEqualTo("reporterId", uid);
        if (limit > 0) {
            query = query.limit(limit);
        }
        return query.addSnapshotListener((snapshot, error) -> {
            if (error != null) {
                callback.onError(error.getMessage());
                return;
            }
            List<Report> reports = new ArrayList<>();
            if (snapshot != null) {
                for (DocumentSnapshot document : snapshot.getDocuments()) {
                    Report report = document.toObject(Report.class);
                    if (report != null) {
                        if (report.getId() == null) {
                            report.setId(document.getId());
                        }
                        reports.add(report);
                    }
                }
            }
            Collections.sort(reports, (a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
            callback.onSuccess(reports);
        });
    }

    /**
     * Dashboard "Laporan aktif": every ACTIVE or MATCHED report of {@code uid}, newest first.
     *
     * <p>Filtered and sorted on the client on purpose: a per-user report list is small (demo
     * scale), the caller needs the full count for the badge anyway, and it avoids a composite
     * index (reporterId + status + createdAt). {@link #listenMyReports} keeps returning every
     * status for "Laporan saya".</p>
     */
    public ListenerRegistration listenMyActiveReports(String uid, RepositoryCallback<List<Report>> callback) {
        return listenMyReports(uid, 0, new RepositoryCallback<List<Report>>() {
            @Override
            public void onSuccess(List<Report> data) {
                List<Report> active = new ArrayList<>();
                for (Report report : data) {
                    if (Report.STATUS_ACTIVE.equals(report.getStatus())
                            || Report.STATUS_MATCHED.equals(report.getStatus())) {
                        active.add(report);
                    }
                }
                callback.onSuccess(active);
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    public ListenerRegistration listenReport(String reportId, RepositoryCallback<Report> callback) {
        return db.collection(Constants.COLLECTION_REPORTS).document(reportId)
                .addSnapshotListener((document, error) -> {
                    if (error != null) {
                        callback.onError(error.getMessage());
                        return;
                    }
                    if (document == null || !document.exists()) {
                        callback.onError("Laporan tidak ditemukan");
                        return;
                    }
                    Report report = document.toObject(Report.class);
                    if (report != null && report.getId() == null) {
                        report.setId(document.getId());
                    }
                    callback.onSuccess(report);
                });
    }

    public void getReport(String reportId, RepositoryCallback<Report> callback) {
        db.collection(Constants.COLLECTION_REPORTS).document(reportId).get()
                .addOnSuccessListener(document -> {
                    Report report = document.toObject(Report.class);
                    if (report != null && report.getId() == null) {
                        report.setId(document.getId());
                    }
                    callback.onSuccess(report);
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    /**
     * Reporter withdraws their own report: status CLOSED (drops out of every list and of
     * matching), and its open match candidates are rejected so the other side stops seeing them.
     */
    public void withdrawReport(Report report, String uid, RepositoryCallback<Void> callback) {
        db.collection(Constants.COLLECTION_REPORTS).document(report.getId())
                .update("status", Report.STATUS_CLOSED)
                .addOnSuccessListener(unused -> {
                    rejectOpenMatches(report, uid);
                    callback.onSuccess(null);
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    private void rejectOpenMatches(Report report, String uid) {
        boolean lost = Report.TYPE_LOST.equals(report.getType());
        db.collection(Constants.COLLECTION_MATCHES)
                .whereEqualTo(lost ? "lostReportId" : "foundReportId", report.getId())
                .whereEqualTo(lost ? "ownerId" : "finderId", uid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        String status = document.getString("status");
                        if (MatchCandidate.STATUS_NEW.equals(status)) {
                            document.getReference().update("status", MatchCandidate.STATUS_REJECTED);
                        }
                    }
                });
    }

    public void updateStatus(String reportId, String status, RepositoryCallback<Void> callback) {
        db.collection(Constants.COLLECTION_REPORTS).document(reportId)
                .update("status", status)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }
}

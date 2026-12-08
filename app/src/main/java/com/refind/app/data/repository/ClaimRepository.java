package com.refind.app.data.repository;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.Filter;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.WriteBatch;
import com.refind.app.data.model.AppNotification;
import com.refind.app.data.model.Claim;
import com.refind.app.data.model.MatchCandidate;
import com.refind.app.data.model.Report;
import com.refind.app.util.Constants;
import com.refind.app.util.RepositoryCallback;

public class ClaimRepository {

    /** Sentinel passed to onError when Firestore rules refuse the claim (wrong answer). */
    public static final String ERROR_WRONG_ANSWER = "claim/wrong-answer";

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final NotificationRepository notificationRepository = new NotificationRepository();

    public void createClaim(Claim claim, RepositoryCallback<Claim> callback) {
        DocumentReference reference =
                db.collection(Constants.COLLECTION_CLAIMS).document();
        claim.setId(reference.getId());
        if (claim.getCreatedAt() == 0) {
            claim.setCreatedAt(System.currentTimeMillis());
        }
        if (claim.getStatus() == null) {
            claim.setStatus(Claim.STATUS_PENDING);
        }
        reference.set(claim)
                .addOnSuccessListener(unused -> callback.onSuccess(claim))
                .addOnFailureListener(e -> {
                    // Rules reject a claim whose answer does not match the private answer.
                    if (e instanceof FirebaseFirestoreException
                            && ((FirebaseFirestoreException) e).getCode()
                            == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        callback.onError(ERROR_WRONG_ANSWER);
                    } else {
                        callback.onError(e.getMessage());
                    }
                });
    }

    /** Newest claim on {@code reportId} that {@code uid} takes part in (owner or finder). */
    public ListenerRegistration listenClaimForReport(String reportId, String uid,
                                                     RepositoryCallback<Claim> callback) {
        return db.collection(Constants.COLLECTION_CLAIMS)
                .where(Filter.and(
                        Filter.equalTo("reportId", reportId),
                        Filter.or(
                                Filter.equalTo("ownerId", uid),
                                Filter.equalTo("finderId", uid))))
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        callback.onError(error.getMessage());
                        return;
                    }
                    if (snapshot == null || snapshot.isEmpty()) {
                        callback.onSuccess(null);
                        return;
                    }
                    Claim newest = null;
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        Claim claim = document.toObject(Claim.class);
                        if (claim == null) {
                            continue;
                        }
                        if (claim.getId() == null) {
                            claim.setId(document.getId());
                        }
                        if (newest == null || claim.getCreatedAt() > newest.getCreatedAt()) {
                            newest = claim;
                        }
                    }
                    callback.onSuccess(newest);
                });
    }

    public void approveAfterOwnerVerification(Claim claim, String reportId, RepositoryCallback<Void> callback) {
        findPairedReportIds(claim, reportId, (lostId, foundId) ->
                commitApprove(claim, reportId, lostId, foundId, callback));
    }

    private interface PairedIdsCallback {
        void onResult(String lostId, String foundId);
    }

    private void findPairedReportIds(Claim claim, String reportId, PairedIdsCallback callback) {
        if (claim != null && claim.getMatchId() != null && !claim.getMatchId().isEmpty()) {
            db.collection(Constants.COLLECTION_MATCHES).document(claim.getMatchId()).get()
                    .addOnSuccessListener(matchDoc -> {
                        if (matchDoc.exists()) {
                            callback.onResult(matchDoc.getString("lostReportId"), matchDoc.getString("foundReportId"));
                        } else {
                            findPairedByReportId(reportId, callback);
                        }
                    })
                    .addOnFailureListener(e -> findPairedByReportId(reportId, callback));
        } else {
            findPairedByReportId(reportId, callback);
        }
    }

    private void findPairedByReportId(String reportId, PairedIdsCallback callback) {
        db.collection(Constants.COLLECTION_MATCHES)
                .where(Filter.or(
                        Filter.equalTo("foundReportId", reportId),
                        Filter.equalTo("lostReportId", reportId)))
                .limit(1)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot != null && !snapshot.isEmpty()) {
                        DocumentSnapshot matchDoc = snapshot.getDocuments().get(0);
                        callback.onResult(matchDoc.getString("lostReportId"), matchDoc.getString("foundReportId"));
                    } else {
                        db.collection(Constants.COLLECTION_REPORTS).document(reportId).get()
                                .addOnSuccessListener(reportDoc -> {
                                    if (reportDoc.exists()) {
                                        callback.onResult(reportDoc.getString("sourceLostReportId"), null);
                                    } else {
                                        callback.onResult(null, null);
                                    }
                                })
                                .addOnFailureListener(e -> callback.onResult(null, null));
                    }
                })
                .addOnFailureListener(e -> callback.onResult(null, null));
    }

    private void commitApprove(Claim claim, String reportId, String lostId, String foundId, RepositoryCallback<Void> callback) {
        WriteBatch batch = db.batch();
        batch.update(db.collection(Constants.COLLECTION_CLAIMS).document(claim.getId()),
                "status", Claim.STATUS_APPROVED,
                "ownerFingerprintVerified", true,
                "attempts", claim.getAttempts());
        batch.update(db.collection(Constants.COLLECTION_REPORTS).document(reportId),
                "status", Report.STATUS_CLAIMED);
        if (lostId != null && !lostId.isEmpty() && !lostId.equals(reportId)) {
            batch.update(db.collection(Constants.COLLECTION_REPORTS).document(lostId),
                    "status", Report.STATUS_CLAIMED);
        }
        if (foundId != null && !foundId.isEmpty() && !foundId.equals(reportId)) {
            batch.update(db.collection(Constants.COLLECTION_REPORTS).document(foundId),
                    "status", Report.STATUS_CLAIMED);
        }
        batch.commit()
                .addOnSuccessListener(unused -> {
                    if (claim.getFinderId() != null) {
                        notificationRepository.push(
                                claim.getFinderId(),
                                "Klaim disetujui",
                                "Pemilik berhasil memverifikasi klaim. Atur pertemuan untuk serah terima.",
                                AppNotification.TYPE_CLAIM,
                                claim.getReportId());
                    }
                    callback.onSuccess(null);
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void completeHandover(Claim claim, String reportId, RepositoryCallback<Void> callback) {
        findPairedReportIds(claim, reportId, (lostId, foundId) ->
                commitHandover(claim, reportId, lostId, foundId, callback));
    }

    private void commitHandover(Claim claim, String reportId, String lostId, String foundId, RepositoryCallback<Void> callback) {
        WriteBatch batch = db.batch();
        batch.update(db.collection(Constants.COLLECTION_CLAIMS).document(claim.getId()),
                "status", Claim.STATUS_COMPLETED,
                "finderFingerprintVerified", true);
        batch.update(db.collection(Constants.COLLECTION_REPORTS).document(reportId),
                "status", Report.STATUS_RETURNED);
        if (lostId != null && !lostId.isEmpty() && !lostId.equals(reportId)) {
            batch.update(db.collection(Constants.COLLECTION_REPORTS).document(lostId),
                    "status", Report.STATUS_RETURNED);
        }
        if (foundId != null && !foundId.isEmpty() && !foundId.equals(reportId)) {
            batch.update(db.collection(Constants.COLLECTION_REPORTS).document(foundId),
                    "status", Report.STATUS_RETURNED);
        }
        if (claim.getMatchId() != null && !claim.getMatchId().isEmpty()) {
            batch.update(db.collection(Constants.COLLECTION_MATCHES).document(claim.getMatchId()),
                    "status", MatchCandidate.STATUS_ACCEPTED);
        }
        batch.commit()
                .addOnSuccessListener(unused -> {
                    if (claim.getOwnerId() != null) {
                        notificationRepository.push(
                                claim.getOwnerId(),
                                "Serah terima selesai",
                                "Fingerprint terverifikasi. Status barang diperbarui menjadi RETURNED.",
                                AppNotification.TYPE_HANDOVER,
                                claim.getReportId());
                    }
                    callback.onSuccess(null);
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    /** Called by the finder: only claims where they are the finder are visible to them. */
    public void completeHandoverByReport(String reportId, String finderUid, RepositoryCallback<Void> callback) {
        db.collection(Constants.COLLECTION_CLAIMS)
                .whereEqualTo("reportId", reportId)
                .whereEqualTo("finderId", finderUid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot == null || snapshot.isEmpty()) {
                        callback.onError("Klaim belum dibuat oleh pemilik");
                        return;
                    }
                    Claim newest = null;
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        Claim claim = document.toObject(Claim.class);
                        if (claim == null) {
                            continue;
                        }
                        if (claim.getId() == null) {
                            claim.setId(document.getId());
                        }
                        if (newest == null || claim.getCreatedAt() > newest.getCreatedAt()) {
                            newest = claim;
                        }
                    }
                    if (newest == null) {
                        callback.onError("Klaim tidak ditemukan");
                        return;
                    }
                    completeHandover(newest, reportId, callback);
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }
}

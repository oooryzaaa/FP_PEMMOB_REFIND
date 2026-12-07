package com.refind.app.data.repository;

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
        com.google.firebase.firestore.DocumentReference reference =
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
        WriteBatch batch = db.batch();
        batch.update(db.collection(Constants.COLLECTION_CLAIMS).document(claim.getId()),
                "status", Claim.STATUS_APPROVED,
                "ownerFingerprintVerified", true,
                "attempts", claim.getAttempts());
        batch.update(db.collection(Constants.COLLECTION_REPORTS).document(reportId),
                "status", Report.STATUS_CLAIMED);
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
        WriteBatch batch = db.batch();
        batch.update(db.collection(Constants.COLLECTION_CLAIMS).document(claim.getId()),
                "status", Claim.STATUS_COMPLETED,
                "finderFingerprintVerified", true);
        batch.update(db.collection(Constants.COLLECTION_REPORTS).document(reportId),
                "status", Report.STATUS_RETURNED);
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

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

    /** Document id of the failed-answer counter for one claimant on one found report. */
    public static String attemptsDocId(String reportId, String uid) {
        return reportId + "_" + uid;
    }

    /**
     * Wrong verification answers already used by {@code uid} on {@code reportId}. A wrong answer
     * creates no claim (rules refuse it), so the count lives in its own document; otherwise
     * leaving and reopening the claim screen would hand out three fresh attempts.
     * Reports 0 when the document is missing or cannot be read.
     */
    public void getFailedAttempts(String reportId, String uid, RepositoryCallback<Integer> callback) {
        db.collection(Constants.COLLECTION_CLAIM_ATTEMPTS).document(attemptsDocId(reportId, uid))
                .get()
                .addOnSuccessListener(snapshot -> {
                    Long count = snapshot.exists() ? snapshot.getLong("count") : null;
                    callback.onSuccess(count == null ? 0 : count.intValue());
                })
                .addOnFailureListener(e -> callback.onSuccess(0));
    }

    /** Stores the new wrong-answer count (rules only let it grow by one). */
    public void recordFailedAttempt(String reportId, String uid, int count) {
        java.util.Map<String, Object> data = new java.util.HashMap<>();
        data.put("reportId", reportId);
        data.put("ownerId", uid);
        data.put("count", count);
        data.put("updatedAt", System.currentTimeMillis());
        db.collection(Constants.COLLECTION_CLAIM_ATTEMPTS).document(attemptsDocId(reportId, uid))
                .set(data)
                .addOnFailureListener(e -> android.util.Log.w("ClaimRepository",
                        "Could not store failed claim attempt: " + e.getMessage()));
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

    /**
     * Finds the match that links found report {@code foundReportId} to the claim's owner.
     * Filters on the caller's own participant field ({@code participantField} == {@code uid})
     * so Firestore rules can prove the query. Prefers {@code preferredMatchId}; otherwise the
     * best non-rejected match whose owner is {@code ownerId}. Never fails: null when none.
     */
    private void findMatchForClaim(String foundReportId, String participantField, String uid,
                                   String ownerId, String preferredMatchId,
                                   RepositoryCallback<MatchCandidate> callback) {
        db.collection(Constants.COLLECTION_MATCHES)
                .whereEqualTo("foundReportId", foundReportId)
                .whereEqualTo(participantField, uid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    MatchCandidate best = null;
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        MatchCandidate match = document.toObject(MatchCandidate.class);
                        if (match == null) {
                            continue;
                        }
                        if (match.getId() == null) {
                            match.setId(document.getId());
                        }
                        if (preferredMatchId != null && preferredMatchId.equals(match.getId())) {
                            best = match;
                            break;
                        }
                        if (MatchCandidate.STATUS_REJECTED.equals(match.getStatus())
                                || (ownerId != null && !ownerId.equals(match.getOwnerId()))) {
                            continue;
                        }
                        if (best == null || match.getScore() > best.getScore()) {
                            best = match;
                        }
                    }
                    callback.onSuccess(best);
                })
                .addOnFailureListener(e -> callback.onSuccess(null));
    }

    public void approveAfterOwnerVerification(Claim claim, String reportId, RepositoryCallback<Void> callback) {
        findMatchForClaim(reportId, "ownerId", claim.getOwnerId(), claim.getOwnerId(),
                claim.getMatchId(), new RepositoryCallback<MatchCandidate>() {
                    @Override
                    public void onSuccess(MatchCandidate match) {
                        commitApproval(claim, reportId, match, callback);
                    }

                    @Override
                    public void onError(String message) {
                        commitApproval(claim, reportId, null, callback);
                    }
                });
    }

    private void commitApproval(Claim claim, String reportId, MatchCandidate match,
                                RepositoryCallback<Void> callback) {
        WriteBatch batch = db.batch();
        batch.update(db.collection(Constants.COLLECTION_CLAIMS).document(claim.getId()),
                "status", Claim.STATUS_APPROVED,
                "ownerFingerprintVerified", true,
                "attempts", claim.getAttempts());
        batch.update(db.collection(Constants.COLLECTION_REPORTS).document(reportId),
                "status", Report.STATUS_CLAIMED);
        if (match != null) {
            // The owner's own lost report leaves the active lists together with the found one.
            if (match.getLostReportId() != null && !match.getLostReportId().isEmpty()) {
                batch.update(db.collection(Constants.COLLECTION_REPORTS).document(match.getLostReportId()),
                        "status", Report.STATUS_CLAIMED);
            }
            batch.update(db.collection(Constants.COLLECTION_MATCHES).document(match.getId()),
                    "status", MatchCandidate.STATUS_ACCEPTED);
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
                    if (match != null) {
                        closeOtherCandidates(match, claim.getOwnerId());
                    }
                    callback.onSuccess(null);
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    /**
     * The owner got their item through {@code accepted}: every other open candidate of the same
     * lost report is now wrong. Reject them and tell those finders, instead of leaving their
     * found reports on "Ada kandidat" forever. Only the owner's own matches are visible here
     * (rules); other owners' candidates on the found report see it as claimed in the UI.
     */
    private void closeOtherCandidates(MatchCandidate accepted, String ownerUid) {
        if (accepted.getLostReportId() == null || ownerUid == null) {
            return;
        }
        db.collection(Constants.COLLECTION_MATCHES)
                .whereEqualTo("lostReportId", accepted.getLostReportId())
                .whereEqualTo("ownerId", ownerUid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        if (document.getId().equals(accepted.getId())
                                || !MatchCandidate.STATUS_NEW.equals(document.getString("status"))) {
                            continue;
                        }
                        document.getReference().update("status", MatchCandidate.STATUS_REJECTED);
                        String finderId = document.getString("finderId");
                        String foundId = document.getString("foundReportId");
                        if (finderId != null && foundId != null) {
                            db.collection(Constants.COLLECTION_REPORTS).document(foundId)
                                    .update("status", Report.STATUS_ACTIVE);
                            notificationRepository.push(finderId,
                                    "Kandidat dibatalkan",
                                    "Pemilik sudah menemukan barangnya lewat laporan lain. Laporan temuanmu aktif lagi.",
                                    AppNotification.TYPE_MATCH,
                                    foundId);
                        }
                    }
                });
    }

    /** Called by the finder: closes the claim and both reports of the match. */
    public void completeHandover(Claim claim, String reportId, String finderUid,
                                 RepositoryCallback<Void> callback) {
        findMatchForClaim(reportId, "finderId", finderUid, claim.getOwnerId(), claim.getMatchId(),
                new RepositoryCallback<MatchCandidate>() {
                    @Override
                    public void onSuccess(MatchCandidate match) {
                        commitHandover(claim, reportId, match, callback);
                    }

                    @Override
                    public void onError(String message) {
                        commitHandover(claim, reportId, null, callback);
                    }
                });
    }

    private void commitHandover(Claim claim, String reportId, MatchCandidate match,
                                RepositoryCallback<Void> callback) {
        WriteBatch batch = db.batch();
        batch.update(db.collection(Constants.COLLECTION_CLAIMS).document(claim.getId()),
                "status", Claim.STATUS_COMPLETED,
                "finderFingerprintVerified", true);
        batch.update(db.collection(Constants.COLLECTION_REPORTS).document(reportId),
                "status", Report.STATUS_RETURNED);
        if (match != null) {
            if (match.getLostReportId() != null && !match.getLostReportId().isEmpty()) {
                batch.update(db.collection(Constants.COLLECTION_REPORTS).document(match.getLostReportId()),
                        "status", Report.STATUS_RETURNED);
            }
            batch.update(db.collection(Constants.COLLECTION_MATCHES).document(match.getId()),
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
                    if (!Claim.STATUS_APPROVED.equals(newest.getStatus())) {
                        callback.onError("Pemilik belum menyelesaikan verifikasi klaim");
                        return;
                    }
                    completeHandover(newest, reportId, finderUid, callback);
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }
}

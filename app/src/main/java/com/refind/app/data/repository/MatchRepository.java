package com.refind.app.data.repository;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.refind.app.data.model.MatchCandidate;
import com.refind.app.data.model.Report;
import com.refind.app.util.Constants;
import com.refind.app.util.RepositoryCallback;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MatchRepository {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public ListenerRegistration listenMatchesForOwner(String ownerId, RepositoryCallback<List<MatchCandidate>> callback) {
        return db.collection(Constants.COLLECTION_MATCHES)
                .whereEqualTo("ownerId", ownerId)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        callback.onError(error.getMessage());
                        return;
                    }
                    List<MatchCandidate> matches = new ArrayList<>();
                    if (snapshot != null) {
                        for (DocumentSnapshot document : snapshot.getDocuments()) {
                            MatchCandidate match = document.toObject(MatchCandidate.class);
                            if (match != null) {
                                if (match.getId() == null) {
                                    match.setId(document.getId());
                                }
                                matches.add(match);
                            }
                        }
                    }
                    Collections.sort(matches, (a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
                    callback.onSuccess(matches);
                });
    }

    /**
     * Listens for the best non-rejected match involving {@code reportId}. Uses a single-field
     * equality query so no composite Firestore index is required.
     */
    public ListenerRegistration listenBestMatchForReport(String reportId, String reportType,
                                                         RepositoryCallback<MatchCandidate> callback) {
        String field = Report.TYPE_LOST.equals(reportType) ? "lostReportId" : "foundReportId";
        return db.collection(Constants.COLLECTION_MATCHES)
                .whereEqualTo(field, reportId)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        callback.onError(error.getMessage());
                        return;
                    }
                    MatchCandidate best = null;
                    if (snapshot != null) {
                        for (DocumentSnapshot document : snapshot.getDocuments()) {
                            MatchCandidate match = document.toObject(MatchCandidate.class);
                            if (match == null) {
                                continue;
                            }
                            if (match.getId() == null) {
                                match.setId(document.getId());
                            }
                            if (MatchCandidate.STATUS_REJECTED.equals(match.getStatus())) {
                                continue;
                            }
                            if (best == null
                                    || match.getScore() > best.getScore()
                                    || (match.getScore() == best.getScore()
                                    && match.getCreatedAt() > best.getCreatedAt())) {
                                best = match;
                            }
                        }
                    }
                    callback.onSuccess(best);
                });
    }

    public void updateStatus(String matchId, String status, RepositoryCallback<Void> callback) {
        db.collection(Constants.COLLECTION_MATCHES).document(matchId)
                .update("status", status)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }
}

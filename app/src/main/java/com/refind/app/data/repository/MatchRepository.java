package com.refind.app.data.repository;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.Filter;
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
     * Listens for the best non-rejected match involving {@code reportId} that {@code uid} takes
     * part in (as owner or finder). The participant filter is required by Firestore rules: a
     * query that could return someone else's match is refused as a whole. Equality-only
     * disjunctions are served by single-field indexes, so no composite index is needed.
     */
    public ListenerRegistration listenBestMatchForReport(String reportId, String reportType, String uid,
                                                         RepositoryCallback<MatchCandidate> callback) {
        String field = Report.TYPE_LOST.equals(reportType) ? "lostReportId" : "foundReportId";
        return db.collection(Constants.COLLECTION_MATCHES)
                .where(Filter.and(
                        Filter.equalTo(field, reportId),
                        Filter.or(
                                Filter.equalTo("ownerId", uid),
                                Filter.equalTo("finderId", uid))))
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

    /** Live view of one match document (null when it does not exist or cannot be read). */
    public ListenerRegistration listenMatch(String matchId, RepositoryCallback<MatchCandidate> callback) {
        return db.collection(Constants.COLLECTION_MATCHES).document(matchId)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        callback.onError(error.getMessage());
                        return;
                    }
                    MatchCandidate match = snapshot != null && snapshot.exists()
                            ? snapshot.toObject(MatchCandidate.class)
                            : null;
                    if (match != null && match.getId() == null) {
                        match.setId(snapshot.getId());
                    }
                    callback.onSuccess(match);
                });
    }

    public void updateStatus(String matchId, String status, RepositoryCallback<Void> callback) {
        db.collection(Constants.COLLECTION_MATCHES).document(matchId)
                .update("status", status)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }
}

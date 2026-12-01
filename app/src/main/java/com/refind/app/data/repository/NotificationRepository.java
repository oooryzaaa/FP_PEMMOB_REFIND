package com.refind.app.data.repository;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.WriteBatch;
import com.refind.app.data.model.AppNotification;
import com.refind.app.util.Constants;
import com.refind.app.util.RepositoryCallback;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class NotificationRepository {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public void push(String userId, String title, String body, String type, String refId) {
        if (userId == null || userId.isEmpty()) {
            return;
        }
        AppNotification notification = new AppNotification();
        notification.setUserId(userId);
        notification.setTitle(title);
        notification.setBody(body);
        notification.setType(type);
        notification.setRefId(refId);
        notification.setRead(false);
        notification.setCreatedAt(System.currentTimeMillis());
        DocumentReference reference = db.collection(Constants.COLLECTION_NOTIFICATIONS).document();
        notification.setId(reference.getId());
        reference.set(notification);
    }

    public ListenerRegistration listenNotifications(String userId, RepositoryCallback<List<AppNotification>> callback) {
        return db.collection(Constants.COLLECTION_NOTIFICATIONS)
                .whereEqualTo("userId", userId)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        callback.onError(error.getMessage());
                        return;
                    }
                    List<AppNotification> notifications = new ArrayList<>();
                    if (snapshot != null) {
                        for (DocumentSnapshot document : snapshot.getDocuments()) {
                            AppNotification notification = document.toObject(AppNotification.class);
                            if (notification != null) {
                                if (notification.getId() == null) {
                                    notification.setId(document.getId());
                                }
                                notifications.add(notification);
                            }
                        }
                    }
                    Collections.sort(notifications, (a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
                    callback.onSuccess(notifications);
                });
    }

    public void markAllRead(String userId, RepositoryCallback<Void> callback) {
        db.collection(Constants.COLLECTION_NOTIFICATIONS)
                .whereEqualTo("userId", userId)
                .whereEqualTo("read", false)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.isEmpty()) {
                        callback.onSuccess(null);
                        return;
                    }
                    WriteBatch batch = db.batch();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        batch.update(document.getReference(), "read", true);
                    }
                    batch.commit()
                            .addOnSuccessListener(unused -> callback.onSuccess(null))
                            .addOnFailureListener(e -> callback.onError(e.getMessage()));
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }
}

package com.refind.app.data.repository;

import android.graphics.Bitmap;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.refind.app.data.model.Item;
import com.refind.app.util.Constants;
import com.refind.app.util.RepositoryCallback;
import com.refind.app.util.StorageUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ItemRepository {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public void createItem(Item item, Bitmap photo, RepositoryCallback<Item> callback) {
        if (photo != null) {
            String path = "items/" + item.getOwnerId() + "/" + System.currentTimeMillis() + ".jpg";
            StorageUtils.uploadBitmap(path, photo, new RepositoryCallback<String>() {
                @Override
                public void onSuccess(String data) {
                    item.setPhotoUrl(data);
                    saveItem(item, callback);
                }

                @Override
                public void onError(String message) {
                    // Non-fatal: keep the item without photoUrl.
                    item.setPhotoUploadFailed(true);
                    saveItem(item, callback);
                }
            });
        } else {
            saveItem(item, callback);
        }
    }

    private void saveItem(Item item, RepositoryCallback<Item> callback) {
        DocumentReference reference = db.collection(Constants.COLLECTION_ITEMS).document();
        item.setId(reference.getId());
        if (item.getCreatedAt() == 0) {
            item.setCreatedAt(System.currentTimeMillis());
        }
        reference.set(item)
                .addOnSuccessListener(unused -> callback.onSuccess(item))
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void updateItem(Item item, Bitmap photo, RepositoryCallback<Item> callback) {
        if (photo != null) {
            String path = "items/" + item.getOwnerId() + "/" + System.currentTimeMillis() + ".jpg";
            StorageUtils.uploadBitmap(path, photo, new RepositoryCallback<String>() {
                @Override
                public void onSuccess(String data) {
                    item.setPhotoUrl(data);
                    saveExisting(item, callback);
                }

                @Override
                public void onError(String message) {
                    // Non-fatal: keep the previous photoUrl.
                    item.setPhotoUploadFailed(true);
                    saveExisting(item, callback);
                }
            });
        } else {
            saveExisting(item, callback);
        }
    }

    private void saveExisting(Item item, RepositoryCallback<Item> callback) {
        db.collection(Constants.COLLECTION_ITEMS).document(item.getId()).set(item)
                .addOnSuccessListener(unused -> callback.onSuccess(item))
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public ListenerRegistration listenItems(String ownerId, RepositoryCallback<List<Item>> callback) {
        return db.collection(Constants.COLLECTION_ITEMS)
                .whereEqualTo("ownerId", ownerId)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        callback.onError(error.getMessage());
                        return;
                    }
                    List<Item> items = new ArrayList<>();
                    if (snapshot != null) {
                        for (DocumentSnapshot document : snapshot.getDocuments()) {
                            Item item = document.toObject(Item.class);
                            if (item != null) {
                                if (item.getId() == null) {
                                    item.setId(document.getId());
                                }
                                items.add(item);
                            }
                        }
                    }
                    Collections.sort(items, (a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
                    callback.onSuccess(items);
                });
    }

    public void getItem(String itemId, RepositoryCallback<Item> callback) {
        db.collection(Constants.COLLECTION_ITEMS).document(itemId).get()
                .addOnSuccessListener(document -> {
                    Item item = document.toObject(Item.class);
                    if (item != null && item.getId() == null) {
                        item.setId(document.getId());
                    }
                    callback.onSuccess(item);
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void getItemByNfcTag(String tagId, RepositoryCallback<Item> callback) {
        db.collection(Constants.COLLECTION_ITEMS)
                .whereEqualTo("nfcTagId", tagId)
                .limit(1)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.isEmpty()) {
                        callback.onSuccess(null);
                        return;
                    }
                    DocumentSnapshot document = snapshot.getDocuments().get(0);
                    Item item = document.toObject(Item.class);
                    if (item != null && item.getId() == null) {
                        item.setId(document.getId());
                    }
                    callback.onSuccess(item);
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void updateNfcTag(String itemId, String nfcTagId, RepositoryCallback<Void> callback) {
        db.collection(Constants.COLLECTION_ITEMS).document(itemId)
                .update("nfcTagId", nfcTagId)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void deleteItem(String itemId, RepositoryCallback<Void> callback) {
        db.collection(Constants.COLLECTION_ITEMS).document(itemId)
                .delete()
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }
}

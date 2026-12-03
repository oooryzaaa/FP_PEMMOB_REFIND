package com.refind.app.util;

import android.graphics.Bitmap;

import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.io.ByteArrayOutputStream;

public final class StorageUtils {

    /** Give up on an upload after this long instead of the SDK default (10 minutes). */
    private static final long MAX_UPLOAD_RETRY_MS = 15_000;

    private StorageUtils() {
    }

    public static void uploadBitmap(String path, Bitmap bitmap, RepositoryCallback<String> callback) {
        if (bitmap == null) {
            callback.onError("Foto kosong");
            return;
        }
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, output);
            byte[] data = output.toByteArray();
            FirebaseStorage storage = FirebaseStorage.getInstance();
            storage.setMaxUploadRetryTimeMillis(MAX_UPLOAD_RETRY_MS);
            StorageReference reference = storage.getReference().child(path);
            reference.putBytes(data)
                    .addOnSuccessListener(snapshot -> reference.getDownloadUrl()
                            .addOnSuccessListener(uri -> callback.onSuccess(uri.toString()))
                            .addOnFailureListener(e -> callback.onError(e.getMessage())))
                    .addOnFailureListener(e -> callback.onError(e.getMessage()));
        } catch (RuntimeException e) {
            // e.g. no storage bucket configured: report it as a normal upload failure.
            callback.onError(e.getMessage());
        }
    }
}

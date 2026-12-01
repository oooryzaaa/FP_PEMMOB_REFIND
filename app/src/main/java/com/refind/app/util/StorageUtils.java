package com.refind.app.util;

import android.graphics.Bitmap;

import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.io.ByteArrayOutputStream;

public final class StorageUtils {

    private StorageUtils() {
    }

    public static void uploadBitmap(String path, Bitmap bitmap, RepositoryCallback<String> callback) {
        if (bitmap == null) {
            callback.onError("Foto kosong");
            return;
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, output);
        byte[] data = output.toByteArray();
        StorageReference reference = FirebaseStorage.getInstance().getReference().child(path);
        reference.putBytes(data)
                .addOnSuccessListener(snapshot -> reference.getDownloadUrl()
                        .addOnSuccessListener(uri -> callback.onSuccess(uri.toString()))
                        .addOnFailureListener(e -> callback.onError(e.getMessage())))
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }
}

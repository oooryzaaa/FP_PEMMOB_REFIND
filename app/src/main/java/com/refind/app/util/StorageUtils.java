package com.refind.app.util;

import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import com.refind.app.BuildConfig;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class StorageUtils {

    private static final String BUCKET_NAME = "refind-photos";
    private static final int UPLOAD_TIMEOUT_MS = 15_000;
    private static final int MAX_ERROR_BODY_LENGTH = 1_024;
    private static final ExecutorService UPLOAD_EXECUTOR = Executors.newFixedThreadPool(2);
    private static final Handler MAIN_THREAD = new Handler(Looper.getMainLooper());

    private StorageUtils() {
    }

    public static void uploadBitmap(String path, Bitmap bitmap, RepositoryCallback<String> callback) {
        if (bitmap == null) {
            postError(callback, "Foto kosong");
            return;
        }
        if (!isValidPath(path)) {
            postError(callback, "Path foto Supabase tidak valid");
            return;
        }

        String supabaseUrl = BuildConfig.SUPABASE_URL.trim();
        String publishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim();
        if (supabaseUrl.isEmpty() || publishableKey.isEmpty()) {
            postError(callback, "Konfigurasi Supabase belum lengkap di local.properties");
            return;
        }
        while (supabaseUrl.endsWith("/")) {
            supabaseUrl = supabaseUrl.substring(0, supabaseUrl.length() - 1);
        }
        if (!supabaseUrl.startsWith("https://")) {
            postError(callback, "URL Supabase harus menggunakan HTTPS");
            return;
        }

        final String baseUrl = supabaseUrl;
        final String encodedPath = Uri.encode(path, "/");
        final byte[] data;
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 80, output)) {
                postError(callback, "Gagal mengubah foto ke format JPEG");
                return;
            }
            data = output.toByteArray();
        } catch (RuntimeException e) {
            postError(callback, errorMessage(e));
            return;
        }

        UPLOAD_EXECUTOR.execute(() -> upload(baseUrl, publishableKey, encodedPath, data, callback));
    }

    private static void upload(
            String baseUrl,
            String publishableKey,
            String encodedPath,
            byte[] data,
            RepositoryCallback<String> callback) {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(baseUrl + "/storage/v1/object/" + BUCKET_NAME + "/" + encodedPath);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(UPLOAD_TIMEOUT_MS);
            connection.setReadTimeout(UPLOAD_TIMEOUT_MS);
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(data.length);
            connection.setRequestProperty("apikey", publishableKey);
            connection.setRequestProperty("Content-Type", "image/jpeg");

            try (OutputStream output = connection.getOutputStream()) {
                output.write(data);
            }

            int responseCode = connection.getResponseCode();
            if (responseCode < HttpURLConnection.HTTP_OK
                    || responseCode >= HttpURLConnection.HTTP_MULT_CHOICE) {
                String responseBody = readErrorBody(connection.getErrorStream());
                String message = "Upload foto Supabase gagal (HTTP " + responseCode + ")";
                if (!responseBody.isEmpty()) {
                    message += ": " + responseBody;
                }
                postError(callback, message);
                return;
            }

            String publicUrl = baseUrl + "/storage/v1/object/public/"
                    + BUCKET_NAME + "/" + encodedPath;
            MAIN_THREAD.post(() -> callback.onSuccess(publicUrl));
        } catch (IOException e) {
            postError(callback, errorMessage(e));
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static boolean isValidPath(String path) {
        if (path == null
                || !(path.startsWith("reports/") || path.startsWith("items/"))
                || !path.endsWith(".jpg")) {
            return false;
        }
        for (String segment : path.split("/")) {
            if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment)) {
                return false;
            }
        }
        return true;
    }

    private static String readErrorBody(InputStream input) throws IOException {
        if (input == null) {
            return "";
        }
        try (InputStream error = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[256];
            int total = 0;
            int count;
            while (total < MAX_ERROR_BODY_LENGTH
                    && (count = error.read(buffer, 0,
                    Math.min(buffer.length, MAX_ERROR_BODY_LENGTH - total))) != -1) {
                output.write(buffer, 0, count);
                total += count;
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8).trim();
        }
    }

    private static String errorMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.trim().isEmpty()
                ? "Terjadi kesalahan saat mengunggah foto ke Supabase"
                : message;
    }

    private static void postError(RepositoryCallback<String> callback, String message) {
        // Callers treat upload failure as non-fatal and show a generic toast; keep the cause.
        android.util.Log.w("StorageUtils", "Photo upload failed: " + message);
        MAIN_THREAD.post(() -> callback.onError(message));
    }
}

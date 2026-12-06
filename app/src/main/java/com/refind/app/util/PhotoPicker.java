package com.refind.app.util;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.exifinterface.media.ExifInterface;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.snackbar.Snackbar;
import com.refind.app.R;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Photo source picker shared by the report and item forms (camera sensor + gallery).
 *
 * <p>Shows a bottom sheet with "Ambil foto" and "Pilih dari galeri", handles the CAMERA runtime
 * permission (denied -> gallery still works, "don't ask again" -> link to app settings), captures
 * into the cache dir through a FileProvider, then downscales to {@link #MAX_SIDE}px, fixes the
 * EXIF rotation and recompresses to JPEG {@link #JPEG_QUALITY}% on a background thread.</p>
 *
 * <p>Must be created while the activity is being initialised (field initialiser or before
 * {@code onStart}) because it registers activity result launchers.</p>
 */
public final class PhotoPicker {

    public interface Listener {
        /** Called on the main thread with the processed photo. */
        void onPhotoReady(@NonNull Bitmap photo);
    }

    public static final int MAX_SIDE = 1280;
    public static final int JPEG_QUALITY = 80;

    private static final String STATE_KEY = "com.refind.app.PhotoPicker";
    private static final String STATE_PENDING_URI = "pendingCameraUri";
    private static final String PHOTO_DIR = "photos";
    private static final String PERMISSION_PREFS = "photo_picker_permissions";
    private static final String CAMERA_REQUEST_COUNT = "camera_request_count";

    private final AppCompatActivity activity;
    private final Listener listener;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final ActivityResultLauncher<String> galleryLauncher;
    private final ActivityResultLauncher<Uri> cameraLauncher;
    private final ActivityResultLauncher<String> permissionLauncher;

    @Nullable
    private Uri pendingCameraUri;

    public PhotoPicker(@NonNull AppCompatActivity activity, @NonNull Listener listener) {
        this.activity = activity;
        this.listener = listener;

        galleryLauncher = activity.registerForActivityResult(
                new ActivityResultContracts.GetContent(), uri -> {
                    if (uri != null) {
                        process(uri);
                    }
                });
        cameraLauncher = activity.registerForActivityResult(
                new ActivityResultContracts.TakePicture(), saved -> {
                    Uri uri = pendingCameraUri;
                    pendingCameraUri = null;
                    if (Boolean.TRUE.equals(saved) && uri != null) {
                        process(uri);
                    }
                });
        permissionLauncher = activity.registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> {
                    if (Boolean.TRUE.equals(granted)) {
                        resetCameraRequestCount();
                        launchCamera();
                    } else {
                        onCameraDenied();
                    }
                });

        // Keep the pending capture uri if the system kills us while the camera app is open.
        activity.getSavedStateRegistry().registerSavedStateProvider(STATE_KEY, () -> {
            Bundle state = new Bundle();
            state.putParcelable(STATE_PENDING_URI, pendingCameraUri);
            return state;
        });
        activity.getLifecycle().addObserver((LifecycleEventObserver) (source, event) -> {
            if (event == Lifecycle.Event.ON_CREATE) {
                Bundle restored = activity.getSavedStateRegistry().consumeRestoredStateForKey(STATE_KEY);
                if (restored != null && pendingCameraUri == null) {
                    pendingCameraUri = restored.getParcelable(STATE_PENDING_URI);
                }
            } else if (event == Lifecycle.Event.ON_DESTROY) {
                executor.shutdownNow();
            }
        });
    }

    /** Opens the "Ambil foto / Pilih dari galeri" bottom sheet. */
    @SuppressLint("InflateParams") // dialog content has no parent to inflate into
    public void show() {
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        View sheet = activity.getLayoutInflater().inflate(R.layout.sheet_photo_source, null);
        dialog.setContentView(sheet);
        dialog.setOnShowListener(d -> {
            // Let our own bg_sheet (surface + border) show instead of the Material default.
            View container = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (container != null) {
                container.setBackgroundResource(android.R.color.transparent);
            }
        });
        sheet.findViewById(R.id.optionCamera).setOnClickListener(v -> {
            dialog.dismiss();
            startCamera();
        });
        sheet.findViewById(R.id.optionGallery).setOnClickListener(v -> {
            dialog.dismiss();
            openGallery();
        });
        dialog.show();
    }

    public void openGallery() {
        try {
            galleryLauncher.launch("image/*");
        } catch (ActivityNotFoundException e) {
            toast(R.string.photo_load_failed);
        }
    }

    public void startCamera() {
        if (!activity.getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            toast(R.string.camera_unavailable);
            return;
        }
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            resetCameraRequestCount();
            launchCamera();
        } else {
            SharedPreferences preferences = activity.getSharedPreferences(
                    PERMISSION_PREFS, AppCompatActivity.MODE_PRIVATE);
            int requestCount = preferences.getInt(CAMERA_REQUEST_COUNT, 0);
            preferences.edit().putInt(CAMERA_REQUEST_COUNT, requestCount + 1).apply();
            permissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchCamera() {
        try {
            File dir = new File(activity.getCacheDir(), PHOTO_DIR);
            if (!dir.exists() && !dir.mkdirs()) {
                toast(R.string.photo_load_failed);
                return;
            }
            clearOldCaptures(dir);
            File file = new File(dir, "capture_" + System.currentTimeMillis() + ".jpg");
            pendingCameraUri = FileProvider.getUriForFile(
                    activity, activity.getPackageName() + ".fileprovider", file);
            cameraLauncher.launch(pendingCameraUri);
        } catch (ActivityNotFoundException e) {
            pendingCameraUri = null;
            toast(R.string.camera_unavailable);
        } catch (IllegalArgumentException e) {
            pendingCameraUri = null;
            toast(R.string.photo_load_failed);
        }
    }

    private void onCameraDenied() {
        View root = activity.findViewById(android.R.id.content);
        boolean canAskAgain = activity.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA);
        int requestCount = activity.getSharedPreferences(
                PERMISSION_PREFS, AppCompatActivity.MODE_PRIVATE)
                .getInt(CAMERA_REQUEST_COUNT, 0);
        if (canAskAgain || requestCount <= 1) {
            Snackbar.make(root, R.string.camera_permission_denied, Snackbar.LENGTH_LONG)
                    .setAction(R.string.add_photo, v -> openGallery())
                    .show();
        } else {
            // "Don't ask again" (or denied twice on Android 11+): only Settings can re-enable it.
            Snackbar.make(root, R.string.camera_permission_settings, Snackbar.LENGTH_LONG)
                    .setAction(R.string.open_settings, v -> openAppSettings())
                    .show();
        }
    }

    private void resetCameraRequestCount() {
        activity.getSharedPreferences(PERMISSION_PREFS, AppCompatActivity.MODE_PRIVATE)
                .edit()
                .remove(CAMERA_REQUEST_COUNT)
                .apply();
    }

    private void openAppSettings() {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", activity.getPackageName(), null));
        try {
            activity.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            activity.startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void process(@NonNull Uri uri) {
        executor.execute(() -> {
            Bitmap photo;
            try {
                photo = decodeForUpload(uri);
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                photo = null;
            }
            Bitmap result = photo;
            mainHandler.post(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) {
                    return;
                }
                if (result == null) {
                    toast(R.string.photo_load_failed);
                } else {
                    listener.onPhotoReady(result);
                }
            });
        });
    }

    /**
     * Downscales so the long side is at most {@link #MAX_SIDE}px, applies the EXIF orientation
     * and recompresses to JPEG so ML Kit sees the same pixels that would be uploaded.
     */
    @Nullable
    private Bitmap decodeForUpload(@NonNull Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = activity.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }

        int longSide = Math.max(bounds.outWidth, bounds.outHeight);
        int sample = 1;
        while (longSide / (sample * 2) >= MAX_SIDE) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        Bitmap bitmap;
        try (InputStream in = activity.getContentResolver().openInputStream(uri)) {
            bitmap = BitmapFactory.decodeStream(in, null, options);
        }
        if (bitmap == null) {
            return null;
        }

        Matrix matrix = new Matrix();
        int decodedLong = Math.max(bitmap.getWidth(), bitmap.getHeight());
        if (decodedLong > MAX_SIDE) {
            float scale = (float) MAX_SIDE / decodedLong;
            matrix.postScale(scale, scale);
        }
        applyExifOrientation(uri, matrix);
        if (!matrix.isIdentity()) {
            Bitmap transformed = Bitmap.createBitmap(
                    bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
            if (transformed != bitmap) {
                bitmap.recycle();
            }
            bitmap = transformed;
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out);
        bitmap.recycle();
        byte[] jpeg = out.toByteArray();
        return BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
    }

    private void applyExifOrientation(@NonNull Uri uri, @NonNull Matrix matrix) {
        int orientation;
        try (InputStream in = activity.getContentResolver().openInputStream(uri)) {
            if (in == null) {
                return;
            }
            orientation = new ExifInterface(in).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (IOException | RuntimeException e) {
            return;
        }
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90:
                matrix.postRotate(90);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                matrix.postRotate(180);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                matrix.postRotate(270);
                break;
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                matrix.postScale(-1, 1);
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                matrix.postScale(1, -1);
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                matrix.postRotate(90);
                matrix.postScale(-1, 1);
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                matrix.postRotate(270);
                matrix.postScale(-1, 1);
                break;
            default:
                break;
        }
    }

    private static void clearOldCaptures(@NonNull File dir) {
        File[] old = dir.listFiles();
        if (old == null) {
            return;
        }
        for (File file : old) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    private void toast(int message) {
        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
    }
}

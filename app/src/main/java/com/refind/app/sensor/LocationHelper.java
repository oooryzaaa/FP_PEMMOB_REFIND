package com.refind.app.sensor;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;

import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

public class LocationHelper {

    public interface Callback {
        void onLocation(double latitude, double longitude);

        void onError(String message);
    }

    private final Context context;
    private final FusedLocationProviderClient client;

    public LocationHelper(Context context) {
        this.context = context.getApplicationContext();
        this.client = LocationServices.getFusedLocationProviderClient(this.context);
    }

    public boolean hasPermission() {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    public void getCurrentLocation(Callback callback) {
        if (!hasPermission()) {
            callback.onError("Izin lokasi belum diberikan");
            return;
        }
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        callback.onLocation(location.getLatitude(), location.getLongitude());
                    } else {
                        getLastLocation(callback);
                    }
                })
                .addOnFailureListener(e -> getLastLocation(callback));
    }

    private void getLastLocation(Callback callback) {
        client.getLastLocation()
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        callback.onLocation(location.getLatitude(), location.getLongitude());
                    } else {
                        callback.onError("Lokasi tidak tersedia");
                    }
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }
}

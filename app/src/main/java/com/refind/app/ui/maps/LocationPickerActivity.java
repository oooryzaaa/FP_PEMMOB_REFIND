package com.refind.app.ui.maps;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.refind.app.R;
import com.refind.app.databinding.ActivityLocationPickerBinding;
import com.refind.app.sensor.LocationHelper;
import com.refind.app.util.Constants;

public class LocationPickerActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final int REQUEST_LOCATION = 701;

    private ActivityLocationPickerBinding binding;
    private GoogleMap googleMap;
    private Marker marker;
    private double latitude;
    private double longitude;
    private LocationHelper locationHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLocationPickerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        locationHelper = new LocationHelper(this);

        latitude = getIntent().getDoubleExtra(Constants.EXTRA_LATITUDE, Constants.DEFAULT_LATITUDE);
        longitude = getIntent().getDoubleExtra(Constants.EXTRA_LONGITUDE, Constants.DEFAULT_LONGITUDE);

        SupportMapFragment mapFragment = SupportMapFragment.newInstance();
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.mapContainer, mapFragment)
                .commit();
        mapFragment.getMapAsync(this);

        binding.btnSave.setOnClickListener(v -> saveLocation());
        binding.btnMyLocation.setOnClickListener(v -> {
            if (hasLocationPermission()) {
                centerOnMyLocation();
            } else {
                requestPermissions(new String[]{
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                }, REQUEST_LOCATION);
            }
        });
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        googleMap = map;
        googleMap.getUiSettings().setZoomControlsEnabled(false);

        LatLng initial = new LatLng(latitude, longitude);
        marker = googleMap.addMarker(new MarkerOptions()
                .position(initial)
                .draggable(true));
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(initial, 16f));

        googleMap.setOnCameraIdleListener(() -> {
            if (marker != null) {
                marker.setPosition(googleMap.getCameraPosition().target);
            }
        });
    }

    private void saveLocation() {
        LatLng selected = marker != null
                ? marker.getPosition()
                : new LatLng(latitude, longitude);
        Intent data = new Intent();
        data.putExtra(Constants.EXTRA_LATITUDE, selected.latitude);
        data.putExtra(Constants.EXTRA_LONGITUDE, selected.longitude);
        setResult(RESULT_OK, data);
        Toast.makeText(this, R.string.location_saved, Toast.LENGTH_SHORT).show();
        finish();
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void centerOnMyLocation() {
        if (googleMap == null) {
            return;
        }
        locationHelper.getCurrentLocation(new LocationHelper.Callback() {
            @Override
            public void onLocation(double lat, double lng) {
                if (googleMap != null) {
                    googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(lat, lng), 17f));
                }
            }

            @Override
            public void onError(String message) {
                Toast.makeText(LocationPickerActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_LOCATION && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            centerOnMyLocation();
        }
    }
}

package com.refind.app.ui.maps;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.refind.app.R;
import com.refind.app.databinding.ActivityLocationPickerBinding;
import com.refind.app.sensor.LocationHelper;
import com.refind.app.util.Constants;

import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.CopyrightOverlay;
import org.osmdroid.views.overlay.Marker;

public class LocationPickerActivity extends AppCompatActivity {

    private static final int REQUEST_LOCATION = 701;

    private ActivityLocationPickerBinding binding;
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

        MapView mapView = binding.mapView;
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);

        GeoPoint initial = new GeoPoint(latitude, longitude);
        mapView.getController().setZoom(16.0);
        mapView.getController().setCenter(initial);
        mapView.getOverlays().add(new CopyrightOverlay(this));

        marker = new Marker(mapView);
        marker.setPosition(initial);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        marker.setDraggable(true);
        mapView.getOverlays().add(marker);
        mapView.invalidate();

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

    private void saveLocation() {
        GeoPoint selected = marker != null && marker.getPosition() != null
                ? marker.getPosition()
                : new GeoPoint(latitude, longitude);
        Intent data = new Intent();
        data.putExtra(Constants.EXTRA_LATITUDE, selected.getLatitude());
        data.putExtra(Constants.EXTRA_LONGITUDE, selected.getLongitude());
        setResult(RESULT_OK, data);
        Toast.makeText(this, R.string.location_saved, Toast.LENGTH_SHORT).show();
        finish();
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void centerOnMyLocation() {
        locationHelper.getCurrentLocation(new LocationHelper.Callback() {
            @Override
            public void onLocation(double lat, double lng) {
                if (binding != null) {
                    GeoPoint point = new GeoPoint(lat, lng);
                    binding.mapView.getController().animateTo(point);
                    binding.mapView.getController().setZoom(17.0);
                    if (marker != null) {
                        marker.setPosition(point);
                        binding.mapView.invalidate();
                    }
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

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null) {
            binding.mapView.onResume();
        }
    }

    @Override
    protected void onPause() {
        if (binding != null) {
            binding.mapView.onPause();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (binding != null) {
            binding.mapView.onDetach();
        }
        super.onDestroy();
    }
}

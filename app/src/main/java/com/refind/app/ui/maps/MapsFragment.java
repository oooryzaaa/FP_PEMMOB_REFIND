package com.refind.app.ui.maps;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.firestore.ListenerRegistration;
import com.refind.app.R;
import com.refind.app.data.model.Report;
import com.refind.app.data.repository.ReportRepository;
import com.refind.app.databinding.FragmentMapsBinding;
import com.refind.app.sensor.LocationHelper;
import com.refind.app.ui.report.ReportDetailActivity;
import com.refind.app.util.Constants;
import com.refind.app.util.RepositoryCallback;

import java.util.List;

public class MapsFragment extends Fragment implements OnMapReadyCallback {

    private static final int REQUEST_LOCATION = 501;

    private FragmentMapsBinding binding;
    private GoogleMap googleMap;
    private final ReportRepository reportRepository = new ReportRepository();
    private ListenerRegistration registration;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentMapsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        SupportMapFragment mapFragment = SupportMapFragment.newInstance();
        getChildFragmentManager()
                .beginTransaction()
                .replace(R.id.mapContainer, mapFragment)
                .commit();
        mapFragment.getMapAsync(this);

        binding.btnMyLocation.setOnClickListener(v -> ensureLocationPermission());
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        googleMap = map;
        googleMap.getUiSettings().setZoomControlsEnabled(false);
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(
                new LatLng(Constants.DEFAULT_LATITUDE, Constants.DEFAULT_LONGITUDE), 14f));

        if (hasLocationPermission()) {
            googleMap.setMyLocationEnabled(true);
        }

        googleMap.setOnMarkerClickListener(marker -> {
            Object tag = marker.getTag();
            if (tag instanceof Report) {
                showReportDialog((Report) tag);
            }
            return true;
        });

        registration = reportRepository.listenActiveReports(null, new RepositoryCallback<List<Report>>() {
            @Override
            public void onSuccess(List<Report> data) {
                renderMarkers(data);
            }

            @Override
            public void onError(String message) {
            }
        });
    }

    private void renderMarkers(List<Report> reports) {
        if (googleMap == null) {
            return;
        }
        googleMap.clear();
        if (reports == null) {
            return;
        }
        for (Report report : reports) {
            LatLng position = new LatLng(report.getLatitude(), report.getLongitude());
            String snippet = Report.TYPE_LOST.equals(report.getType()) ? "Barang hilang" : "Barang temuan";
            Marker marker = googleMap.addMarker(new MarkerOptions()
                    .position(position)
                    .title(report.getItemName())
                    .snippet(snippet));
            if (marker != null) {
                marker.setTag(report);
            }
        }
    }

    private void showReportDialog(Report report) {
        new AlertDialog.Builder(requireContext())
                .setTitle(report.getItemName())
                .setMessage(report.getDescription())
                .setPositiveButton(R.string.view_detail, (dialog, which) -> {
                    Intent intent = new Intent(requireContext(), ReportDetailActivity.class);
                    intent.putExtra(Constants.EXTRA_REPORT_ID, report.getId());
                    startActivity(intent);
                })
                .setNegativeButton(R.string.close, null)
                .show();
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void ensureLocationPermission() {
        if (hasLocationPermission()) {
            centerOnMyLocation();
        } else {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            }, REQUEST_LOCATION);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_LOCATION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (googleMap != null) {
                    googleMap.setMyLocationEnabled(true);
                }
                centerOnMyLocation();
            } else {
                Toast.makeText(requireContext(), R.string.location_permission_denied, Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void centerOnMyLocation() {
        if (googleMap == null) {
            return;
        }
        new LocationHelper(requireContext()).getCurrentLocation(new LocationHelper.Callback() {
            @Override
            public void onLocation(double latitude, double longitude) {
                if (googleMap != null) {
                    googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(
                            new LatLng(latitude, longitude), 16f));
                }
            }

            @Override
            public void onError(String message) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        if (registration != null) {
            registration.remove();
        }
        googleMap = null;
        super.onDestroyView();
        binding = null;
    }
}

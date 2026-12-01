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

import com.google.firebase.firestore.ListenerRegistration;
import com.refind.app.R;
import com.refind.app.data.model.Report;
import com.refind.app.data.repository.ReportRepository;
import com.refind.app.databinding.FragmentMapsBinding;
import com.refind.app.sensor.LocationHelper;
import com.refind.app.ui.report.ReportDetailActivity;
import com.refind.app.util.Constants;
import com.refind.app.util.RepositoryCallback;

import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.CopyrightOverlay;
import org.osmdroid.views.overlay.Marker;

import java.util.List;

public class MapsFragment extends Fragment {

    private static final int REQUEST_LOCATION = 501;

    private FragmentMapsBinding binding;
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
        MapView mapView = binding.mapView;
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(14.0);
        mapView.getController().setCenter(
                new GeoPoint(Constants.DEFAULT_LATITUDE, Constants.DEFAULT_LONGITUDE));
        mapView.getOverlays().add(new CopyrightOverlay(requireContext()));
        mapView.invalidate();

        binding.btnMyLocation.setOnClickListener(v -> ensureLocationPermission());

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
        if (binding == null) {
            return;
        }
        MapView mapView = binding.mapView;
        clearMarkers(mapView);
        if (reports != null) {
            for (Report report : reports) {
                Marker marker = new Marker(mapView);
                marker.setPosition(new GeoPoint(report.getLatitude(), report.getLongitude()));
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                marker.setTitle(report.getItemName());
                marker.setSnippet(Report.TYPE_LOST.equals(report.getType())
                        ? "Barang hilang" : "Barang temuan");
                marker.setRelatedObject(report);
                marker.setOnMarkerClickListener((clicked, map) -> {
                    if (clicked.getRelatedObject() instanceof Report) {
                        showReportDialog((Report) clicked.getRelatedObject());
                    }
                    return true;
                });
                mapView.getOverlays().add(marker);
            }
        }
        mapView.invalidate();
    }

    private void clearMarkers(MapView mapView) {
        for (int i = mapView.getOverlays().size() - 1; i >= 0; i--) {
            if (mapView.getOverlays().get(i) instanceof Marker) {
                mapView.getOverlays().remove(i);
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
                centerOnMyLocation();
            } else {
                Toast.makeText(requireContext(), R.string.location_permission_denied, Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void centerOnMyLocation() {
        if (binding == null) {
            return;
        }
        new LocationHelper(requireContext()).getCurrentLocation(new LocationHelper.Callback() {
            @Override
            public void onLocation(double latitude, double longitude) {
                if (binding != null) {
                    binding.mapView.getController().animateTo(new GeoPoint(latitude, longitude));
                    binding.mapView.getController().setZoom(16.0);
                }
            }

            @Override
            public void onError(String message) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            binding.mapView.onResume();
        }
    }

    @Override
    public void onPause() {
        if (binding != null) {
            binding.mapView.onPause();
        }
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        if (registration != null) {
            registration.remove();
        }
        if (binding != null) {
            binding.mapView.onDetach();
        }
        super.onDestroyView();
        binding = null;
    }
}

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
    /** "Posisimu" marker; kept apart from report markers so a list refresh keeps it. */
    private Marker myMarker;
    private boolean centeredOnMe;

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
        if (hasLocationPermission()) {
            // Show where the user is right away; only the button asks for permission.
            centerOnMyLocation();
        }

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
            java.util.Map<String, Integer> seen = new java.util.HashMap<>();
            // Lost pins first, so found pins (what most people are looking for) stay on top.
            List<Report> ordered = new java.util.ArrayList<>(reports);
            java.util.Collections.sort(ordered, (a, b) -> Boolean.compare(
                    !Report.TYPE_LOST.equals(a.getType()), !Report.TYPE_LOST.equals(b.getType())));
            for (Report report : ordered) {
                boolean lost = Report.TYPE_LOST.equals(report.getType());
                Marker marker = new Marker(mapView);
                marker.setIcon(ContextCompat.getDrawable(requireContext(),
                        lost ? R.drawable.ic_pin_lost : R.drawable.ic_pin_found));
                marker.setPosition(spread(report.getLatitude(), report.getLongitude(), seen));
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                marker.setTitle(report.getItemName());
                marker.setSnippet(getString(lost ? R.string.map_legend_lost : R.string.map_legend_found));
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

    /**
     * Reports filed from the same spot share exact coordinates and would hide each other.
     * Every repeat of a position is moved a few dozen meters around it, so each pin stays
     * tappable once zoomed in.
     */
    static GeoPoint spread(double lat, double lng, java.util.Map<String, Integer> seen) {
        // ~11 m cells: GPS fixes taken at the same spot differ by a few meters.
        String key = String.format(java.util.Locale.US, "%.4f,%.4f", lat, lng);
        Integer count = seen.get(key);
        int n = count == null ? 0 : count;
        seen.put(key, n + 1);
        if (n == 0) {
            return new GeoPoint(lat, lng);
        }
        double radius = 0.0003 * (1 + (n - 1) / 6); // ~33 m, next ring every 6 pins
        double angle = Math.toRadians(60 * ((n - 1) % 6));
        return new GeoPoint(lat + radius * Math.cos(angle), lng + radius * Math.sin(angle));
    }

    private void clearMarkers(MapView mapView) {
        for (int i = mapView.getOverlays().size() - 1; i >= 0; i--) {
            if (mapView.getOverlays().get(i) instanceof Marker
                    && mapView.getOverlays().get(i) != myMarker) {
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
            centerOnMyLocation(true);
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
                centerOnMyLocation(true);
            } else {
                Toast.makeText(requireContext(), R.string.location_permission_denied, Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void showMyMarker(GeoPoint point) {
        MapView mapView = binding.mapView;
        if (myMarker == null) {
            myMarker = new Marker(mapView);
            myMarker.setIcon(ContextCompat.getDrawable(requireContext(), R.drawable.ic_pin_me));
            myMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
            myMarker.setTitle(getString(R.string.map_legend_me));
            myMarker.setInfoWindow(null);
            mapView.getOverlays().add(myMarker);
        }
        myMarker.setPosition(point);
        mapView.invalidate();
    }

    private void centerOnMyLocation() {
        centerOnMyLocation(false);
    }

    private void centerOnMyLocation(boolean userAsked) {
        if (binding == null) {
            return;
        }
        new LocationHelper(requireContext()).getCurrentLocation(new LocationHelper.Callback() {
            @Override
            public void onLocation(double latitude, double longitude) {
                if (binding == null) {
                    return;
                }
                GeoPoint me = new GeoPoint(latitude, longitude);
                showMyMarker(me);
                if (!centeredOnMe || userAsked) {
                    centeredOnMe = true;
                    binding.mapView.getController().setZoom(16.0);
                    binding.mapView.getController().animateTo(me);
                }
            }

            @Override
            public void onError(String message) {
                if (userAsked && isAdded()) {
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                }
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
        myMarker = null;
        centeredOnMe = false;
        super.onDestroyView();
        binding = null;
    }
}

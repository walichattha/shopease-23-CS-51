package pk.edu.nfciet.shopease;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.firebase.firestore.FirebaseFirestore;

import org.osmdroid.config.Configuration;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.util.ArrayList;
import java.util.List;

public class PickupPointsActivity extends AppCompatActivity {

    private MapView mapView;
    private RecyclerView rvPickupPoints;
    private PickupPointAdapter adapter;
    private TextView tvStatus;
    private ProgressBar progress;
    private Button btnFindNearest;

    private final List<PickupPoint> pointsList = new ArrayList<>();
    private FusedLocationProviderClient locationClient;
    private Location userLocation = null;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean fine = result.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);
                Boolean coarse = result.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false);
                if (Boolean.TRUE.equals(fine) || Boolean.TRUE.equals(coarse)) {
                    getUserLocation();
                } else {
                    tvStatus.setText("Location denied. Choose from the list below.");
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Context ctx = getApplicationContext();
        Configuration.getInstance().load(ctx, PreferenceManager.getDefaultSharedPreferences(ctx));

        setContentView(R.layout.activity_pickup_points);

        setSupportActionBar(findViewById(R.id.toolbar));
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        mapView = findViewById(R.id.mapView);
        mapView.setMultiTouchControls(true);
        GeoPoint faisalabad = new GeoPoint(31.4187, 73.0791);
        mapView.getController().setZoom(13.0);
        mapView.getController().setCenter(faisalabad);

        tvStatus = findViewById(R.id.tvStatus);
        progress = findViewById(R.id.progress);
        btnFindNearest = findViewById(R.id.btnFindNearest);

        locationClient = LocationServices.getFusedLocationProviderClient(this);

        rvPickupPoints = findViewById(R.id.rvPickupPoints);
        rvPickupPoints.setLayoutManager(new LinearLayoutManager(this));

        adapter = new PickupPointAdapter(this::selectPoint);
        rvPickupPoints.setAdapter(adapter);

        btnFindNearest.setOnClickListener(v -> requestLocation());

        loadPickupPoints();
    }

    private void loadPickupPoints() {
        progress.setVisibility(View.VISIBLE);
        tvStatus.setText("Loading pickup points...");

        FirebaseFirestore.getInstance().collection("pickupPoints").get()
                .addOnSuccessListener(snap -> {
                    progress.setVisibility(View.GONE);
                    pointsList.clear();
                    List<PickupPoint> list = snap.toObjects(PickupPoint.class);
                    pointsList.addAll(list);

                    if (pointsList.isEmpty()) {
                        tvStatus.setText("No pickup points found.");
                    } else {
                        tvStatus.setText("Showing " + pointsList.size() + " pickup points.");
                    }

                    adapter.setItems(pointsList, null);
                    showMarkers();
                })
                .addOnFailureListener(e -> {
                    progress.setVisibility(View.GONE);
                    tvStatus.setText("Could not load pickup points.");
                });
    }

    private void requestLocation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            getUserLocation();
        } else {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    @SuppressLint("MissingPermission")
    private void getUserLocation() {
        tvStatus.setText("Finding your location...");
        locationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        userLocation = location;
                        showMarkers();
                        tvStatus.setText("Location found (±" + (int) location.getAccuracy() + "m).");
                    } else {
                        tvStatus.setText("Turn on location and try again.");
                    }
                })
                .addOnFailureListener(e -> tvStatus.setText("Could not get location. Choose from list."));
    }

    private void showMarkers() {
        mapView.getOverlays().clear();

        if (userLocation != null) {
            GeoPoint userPt = new GeoPoint(userLocation.getLatitude(), userLocation.getLongitude());
            Marker userMarker = new Marker(mapView);
            userMarker.setPosition(userPt);
            userMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            userMarker.setTitle("You are here");
            userMarker.setSnippet("Accuracy: " + (int) userLocation.getAccuracy() + "m");
            mapView.getOverlays().add(userMarker);
            mapView.getController().animateTo(userPt);
        }

        for (PickupPoint p : pointsList) {
            GeoPoint pt = new GeoPoint(p.lat, p.lng);
            Marker marker = new Marker(mapView);
            marker.setPosition(pt);
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            marker.setTitle(p.name);
            marker.setSnippet(p.address);

            marker.setOnMarkerClickListener((m, mv) -> {
                if (m.isInfoWindowShown()) {
                    selectPoint(p);
                } else {
                    m.showInfoWindow();
                }
                return true;
            });

            mapView.getOverlays().add(marker);
        }

        mapView.invalidate();
    }

    private void selectPoint(PickupPoint point) {
        Intent data = new Intent();
        data.putExtra("selectedPoint", point);
        setResult(RESULT_OK, data);
        finish();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mapView != null) mapView.onPause();
    }
}

package pk.edu.nfciet.shopease;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import org.osmdroid.config.Configuration;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.infowindow.InfoWindow;
import org.osmdroid.views.overlay.infowindow.MarkerInfoWindow;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class PickupPointsActivity extends AppCompatActivity {

    private MapView mapView;
    private RecyclerView rvPickupPoints;
    private PickupPointAdapter adapter;
    private TextView tvStatus;
    private ProgressBar progress;
    private EditText etSearch;
    private Button btnFindNearest;

    private final List<PickupPoint> pointsList = new ArrayList<>();
    private final List<PickupPoint> filteredList = new ArrayList<>();
    private FusedLocationProviderClient locationClient;
    private Location userLocation = null;
    private String nearestPointId = null;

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
        etSearch = findViewById(R.id.etSearch);
        btnFindNearest = findViewById(R.id.btnFindNearest);

        locationClient = LocationServices.getFusedLocationProviderClient(this);

        rvPickupPoints = findViewById(R.id.rvPickupPoints);
        rvPickupPoints.setLayoutManager(new LinearLayoutManager(this));

        adapter = new PickupPointAdapter(this::selectPoint);
        adapter.setDirectionsListener(this::openDirections);
        rvPickupPoints.setAdapter(adapter);

        btnFindNearest.setOnClickListener(v -> requestLocation());

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterPoints(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        loadPickupPoints();
    }

    private void loadPickupPoints() {
        progress.setVisibility(View.VISIBLE);
        tvStatus.setText("Loading pickup points...");

        FirebaseFirestore.getInstance().collection("pickupPoints").get()
                .addOnSuccessListener(snap -> {
                    progress.setVisibility(View.GONE);
                    pointsList.clear();
                    for (DocumentSnapshot doc : snap.getDocuments()) {
                        PickupPoint p = doc.toObject(PickupPoint.class);
                        if (p != null) {
                            p.id = doc.getId();
                            pointsList.add(p);
                        }
                    }

                    if (pointsList.isEmpty()) {
                        tvStatus.setText("No pickup points found.");
                    } else {
                        tvStatus.setText("Showing " + pointsList.size() + " pickup points.");
                    }

                    if (userLocation != null) {
                        calculateDistancesAndSort();
                    } else {
                        filterPoints(etSearch.getText().toString());
                    }
                    showMarkers();
                })
                .addOnFailureListener(e -> {
                    progress.setVisibility(View.GONE);
                    tvStatus.setText("Could not load pickup points.");
                });
    }

    private void filterPoints(String query) {
        filteredList.clear();
        String q = query.toLowerCase().trim();

        for (PickupPoint p : pointsList) {
            if (q.isEmpty() || contains(p.name, q) || contains(p.address, q)) {
                filteredList.add(p);
            }
        }

        adapter.setItems(filteredList, nearestPointId);
    }

    private boolean contains(String text, String q) {
        return text != null && text.toLowerCase().contains(q);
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
                        calculateDistancesAndSort();
                        showMarkers();
                    } else {
                        locationClient.getLastLocation().addOnSuccessListener(lastLoc -> {
                            if (lastLoc != null) {
                                userLocation = lastLoc;
                                calculateDistancesAndSort();
                                showMarkers();
                            } else {
                                tvStatus.setText("Turn on location and try again.");
                            }
                        });
                    }
                })
                .addOnFailureListener(e -> tvStatus.setText("Could not get location. Choose from list."));
    }

    private void calculateDistancesAndSort() {
        if (userLocation == null) return;
        if (pointsList.isEmpty()) {
            tvStatus.setText("Location found, but no pickup points are loaded.");
            return;
        }

        float[] results = new float[1];
        PickupPoint nearest = null;
        double minDistance = Double.MAX_VALUE;

        for (PickupPoint p : pointsList) {
            Location.distanceBetween(userLocation.getLatitude(), userLocation.getLongitude(), p.lat, p.lng, results);
            p.distance = results[0] / 1000.0;

            if (p.distance < minDistance) {
                minDistance = p.distance;
                nearest = p;
            }
        }

        if (nearest != null) {
            nearestPointId = nearest.id;
            tvStatus.setText("Nearest: " + nearest.name + " (" + String.format(Locale.US, "%.1f km", minDistance) + ")");
        }

        Collections.sort(pointsList, (p1, p2) -> Double.compare(p1.distance, p2.distance));
        filterPoints(etSearch.getText().toString());
    }

    private void showMarkers() {
        InfoWindow.closeAllInfoWindowsOn(mapView);
        mapView.getOverlays().clear();

        List<GeoPoint> boundsPts = new ArrayList<>();

        if (userLocation != null) {
            GeoPoint userPt = new GeoPoint(userLocation.getLatitude(), userLocation.getLongitude());
            boundsPts.add(userPt);

            Marker userMarker = new Marker(mapView);
            userMarker.setPosition(userPt);
            userMarker.setIcon(ContextCompat.getDrawable(this, R.drawable.ic_my_location_dot));
            userMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
            userMarker.setTitle("You are here");
            userMarker.setSnippet("Accuracy: " + (int) userLocation.getAccuracy() + "m");
            mapView.getOverlays().add(userMarker);
        }

        for (PickupPoint p : pointsList) {
            GeoPoint pt = new GeoPoint(p.lat, p.lng);
            if (p.id != null && p.id.equals(nearestPointId)) {
                boundsPts.add(pt);
            }

            Marker marker = new Marker(mapView);
            marker.setPosition(pt);
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            marker.setTitle(p.name);
            marker.setSnippet(p.address);

            MarkerInfoWindow bubble = new MarkerInfoWindow(
                    org.osmdroid.library.R.layout.bonuspack_bubble, mapView);
            bubble.getView().setOnTouchListener((v, event) -> {
                if (event.getAction() == MotionEvent.ACTION_UP) selectPoint(p);
                return true;
            });
            marker.setInfoWindow(bubble);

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

        if (boundsPts.size() >= 2) {
            BoundingBox box = BoundingBox.fromGeoPoints(boundsPts);
            int padding = Math.min(150, Math.max(50, mapView.getHeight() / 4));
            mapView.zoomToBoundingBox(box, true, padding);
        } else if (userLocation != null) {
            mapView.getController().animateTo(new GeoPoint(userLocation.getLatitude(), userLocation.getLongitude()));
        }

        mapView.invalidate();
    }

    private void selectPoint(PickupPoint point) {
        Intent data = new Intent();
        data.putExtra("selectedPoint", point);
        setResult(RESULT_OK, data);
        finish();
    }

    private void openDirections(PickupPoint point) {
        Uri uri = Uri.parse("geo:" + point.lat + "," + point.lng + "?q=" + Uri.encode(point.lat + "," + point.lng + "(" + point.name + ")"));
        Intent mapIntent = new Intent(Intent.ACTION_VIEW, uri);
        try {
            startActivity(mapIntent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No map application found", Toast.LENGTH_SHORT).show();
        }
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

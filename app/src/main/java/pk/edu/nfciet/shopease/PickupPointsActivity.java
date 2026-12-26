package pk.edu.nfciet.shopease;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class PickupPointsActivity extends AppCompatActivity {

    private RecyclerView rvPickupPoints;
    private PickupPointAdapter adapter;
    private TextView tvStatus;
    private ProgressBar progress;

    private final List<PickupPoint> pointsList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pickup_points);

        setSupportActionBar(findViewById(R.id.toolbar));
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        tvStatus = findViewById(R.id.tvStatus);
        progress = findViewById(R.id.progress);

        rvPickupPoints = findViewById(R.id.rvPickupPoints);
        rvPickupPoints.setLayoutManager(new LinearLayoutManager(this));

        adapter = new PickupPointAdapter(this::selectPoint);
        rvPickupPoints.setAdapter(adapter);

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
                })
                .addOnFailureListener(e -> {
                    progress.setVisibility(View.GONE);
                    tvStatus.setText("Could not load pickup points.");
                });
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
}

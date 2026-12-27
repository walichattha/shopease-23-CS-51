package pk.edu.nfciet.shopease;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CheckoutActivity extends AppCompatActivity {

    private EditText etName, etPhone, etCity, etAddress;
    private RadioGroup rgDelivery;
    private RadioButton rbHome, rbPickup;
    private LinearLayout layoutHomeAddress, layoutPickup;
    private Button btnChoosePickup, btnPlace;
    private TextView tvPickupDetails, tvSummary;
    private ProgressBar progress;

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private CollectionReference cartRef;
    private List<DocumentSnapshot> cartDocs = new ArrayList<>();
    private long subtotal, delivery;
    private PickupPoint selectedPickupPoint = null;

    private final ActivityResultLauncher<Intent> pickupLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    PickupPoint point = (PickupPoint) result.getData().getSerializableExtra("selectedPoint");
                    if (point != null) {
                        selectedPickupPoint = point;
                        btnChoosePickup.setText("Change");
                        tvPickupDetails.setText(point.name + "\n" + point.address);
                        tvPickupDetails.setVisibility(View.VISIBLE);
                        updateDeliveryFee();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_checkout);

        setSupportActionBar(findViewById(R.id.toolbar));
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        etName = findViewById(R.id.etName);
        etPhone = findViewById(R.id.etPhone);
        etCity = findViewById(R.id.etCity);
        etAddress = findViewById(R.id.etAddress);

        rgDelivery = findViewById(R.id.rgDelivery);
        rbHome = findViewById(R.id.rbHome);
        rbPickup = findViewById(R.id.rbPickup);

        layoutHomeAddress = findViewById(R.id.layoutHomeAddress);
        layoutPickup = findViewById(R.id.layoutPickup);

        btnChoosePickup = findViewById(R.id.btnChoosePickup);
        tvPickupDetails = findViewById(R.id.tvPickupDetails);
        tvSummary = findViewById(R.id.tvSummary);
        btnPlace = findViewById(R.id.btnPlaceOrder);
        progress = findViewById(R.id.progress);

        rgDelivery.setOnCheckedChangeListener((group, checkedId) -> {
            boolean isPickup = (checkedId == R.id.rbPickup);
            layoutHomeAddress.setVisibility(isPickup ? View.GONE : View.VISIBLE);
            layoutPickup.setVisibility(isPickup ? View.VISIBLE : View.GONE);
            updateDeliveryFee();
        });

        btnChoosePickup.setOnClickListener(v -> {
            Intent intent = new Intent(this, PickupPointsActivity.class);
            pickupLauncher.launch(intent);
        });

        String uid = FirebaseAuth.getInstance().getUid();
        if (uid != null) {
            db.collection("users").document(uid).get().addOnSuccessListener(doc -> {
                if (doc.exists()) {
                    if (doc.getString("name") != null) etName.setText(doc.getString("name"));
                    if (doc.getString("phone") != null) etPhone.setText(doc.getString("phone"));
                    if (doc.getString("city") != null) etCity.setText(doc.getString("city"));
                    if (doc.getString("address") != null) etAddress.setText(doc.getString("address"));
                }
            });

            cartRef = db.collection("carts").document(uid).collection("items");
            cartRef.get().addOnSuccessListener(snap -> {
                cartDocs = snap.getDocuments();
                subtotal = 0;
                for (DocumentSnapshot d : cartDocs) {
                    Long p = d.getLong("price");
                    Long q = d.getLong("quantity");
                    if (p != null && q != null) {
                        subtotal += p * q;
                    }
                }
                updateDeliveryFee();
            });
        }

        btnPlace.setOnClickListener(v -> placeOrder());
    }

    private void updateDeliveryFee() {
        if (rbPickup.isChecked()) {
            delivery = 0;
            tvSummary.setText(cartDocs.size() + " items · Delivery: Rs 0 · Total: Rs " + subtotal);
        } else {
            delivery = subtotal >= 5000 ? 0 : 200;
            tvSummary.setText(cartDocs.size() + " items · Delivery: Rs " + delivery + " · Total: Rs " + (subtotal + delivery));
        }
    }

    private void placeOrder() {
        String name = etName.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        boolean isPickup = rbPickup.isChecked();

        if (name.isEmpty()) { etName.setError("Enter your name"); return; }
        if (!phone.matches("03\\d{9}")) { etPhone.setError("11 digits starting with 03"); return; }

        String city = "";
        String address = "";

        if (!isPickup) {
            city = etCity.getText().toString().trim();
            address = etAddress.getText().toString().trim();
            if (city.isEmpty()) { etCity.setError("Enter your city"); return; }
            if (address.isEmpty()) { etAddress.setError("Enter your address"); return; }
        } else {
            if (selectedPickupPoint == null) {
                Toast.makeText(this, "Choose a pickup point", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        if (cartDocs.isEmpty()) {
            Toast.makeText(this, "Your cart is empty", Toast.LENGTH_SHORT).show();
            return;
        }

        List<Map<String, Object>> items = new ArrayList<>();
        for (DocumentSnapshot d : cartDocs) {
            Map<String, Object> it = new HashMap<>();
            it.put("productId", d.getId());
            it.put("title", d.getString("title"));
            it.put("price", d.getLong("price"));
            it.put("quantity", d.getLong("quantity"));
            items.add(it);
        }

        Map<String, Object> order = new HashMap<>();
        order.put("userId", FirebaseAuth.getInstance().getUid());
        order.put("customerName", name);
        order.put("customerPhone", phone);
        order.put("items", items);
        order.put("subtotal", subtotal);
        order.put("deliveryFee", delivery);
        order.put("total", subtotal + delivery);
        order.put("paymentMethod", "COD");
        order.put("status", "placed");
        order.put("createdAt", FieldValue.serverTimestamp());

        if (isPickup) {
            order.put("deliveryType", "pickup");
            Map<String, Object> pointData = new HashMap<>();
            pointData.put("id", selectedPickupPoint.id);
            pointData.put("name", selectedPickupPoint.name);
            pointData.put("address", selectedPickupPoint.address);
            pointData.put("location", new GeoPoint(selectedPickupPoint.lat, selectedPickupPoint.lng));
            order.put("pickupPoint", pointData);
        } else {
            order.put("deliveryType", "home");
            Map<String, Object> addr = new HashMap<>();
            addr.put("name", name);
            addr.put("phone", phone);
            addr.put("city", city);
            addr.put("street", address);
            order.put("address", addr);
        }

        btnPlace.setEnabled(false);
        progress.setVisibility(View.VISIBLE);

        WriteBatch batch = db.batch();
        DocumentReference orderRef = db.collection("orders").document();
        batch.set(orderRef, order);
        for (DocumentSnapshot d : cartDocs) batch.delete(d.getReference());

        batch.commit()
                .addOnSuccessListener(v -> {
                    String pickupName = isPickup ? selectedPickupPoint.name : null;
                    OrderNotifier.show(getApplicationContext(), orderRef.getId(), pickupName);
                    Toast.makeText(this, "Order placed! ID: " + orderRef.getId(), Toast.LENGTH_LONG).show();
                    Intent i = new Intent(this, ProductListActivity.class);
                    i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(i);
                })
                .addOnFailureListener(e -> {
                    btnPlace.setEnabled(true);
                    progress.setVisibility(View.GONE);
                    Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    @Override
    public boolean onSupportNavigateUp() { finish(); return true; }
}

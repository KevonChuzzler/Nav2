package com.navipark.app;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;

import java.util.ArrayList;

public class SpotSelectionActivity extends AppCompatActivity {

    private String selectedBay = "";
    private Button selectedButton = null;
    private String locationName = "";
    private boolean isMotorbike = false;
    private String vehicleClass = "Car";
    private GridLayout gridSpots;
    private TextView tvSelectedSpot;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_spot_selection);

        locationName = getIntent().getStringExtra("selected_location");
        if (locationName == null) locationName = "Unknown";

        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();

        tvSelectedSpot        = findViewById(R.id.tvSelectedSpot);
        gridSpots             = findViewById(R.id.gridSpots);
        TextView tvLocationName = findViewById(R.id.tvLocationName);
        Button btnProceed     = findViewById(R.id.btnProceedBooking);

        tvLocationName.setText(locationName + " — Select a Bay");

        // Get user's primary vehicle class from Firestore
        FirestoreHelper.getVehicles(uid).addOnSuccessListener(snap -> {
            if (!snap.isEmpty()) {
                String vc = snap.getDocuments().get(0).getString("vehicleClass");
                if (vc != null) {
                    vehicleClass = vc;
                    isMotorbike  = "Motorbike".equalsIgnoreCase(vc);
                }
            }
            loadBays();
        });

        btnProceed.setOnClickListener(v -> {
            if (selectedBay.isEmpty()) {
                Toast.makeText(this, "Select a bay first", Toast.LENGTH_SHORT).show(); return;
            }
            Intent i = new Intent(this, BookingActivity.class);
            i.putExtra("selected_location", locationName);
            i.putExtra("selected_bay", selectedBay);
            i.putExtra("is_motorbike", isMotorbike);
            i.putExtra("vehicle_class", vehicleClass);
            startActivity(i);
        });

        // Real-time bay updates
        FirestoreHelper.getDb().collection(FirestoreHelper.COL_BAYS)
            .whereEqualTo("location", locationName)
            .addSnapshotListener((snap, e) -> { if (snap != null) loadBays(); });
    }

    private void loadBays() {
        FirestoreHelper.getDb().collection(FirestoreHelper.COL_BAYS)
            .whereEqualTo("location", locationName)
            .orderBy("name", Query.Direction.ASCENDING)
            .get()
            .addOnSuccessListener(snap -> {
                gridSpots.removeAllViews();
                gridSpots.setColumnCount(5);

                for (DocumentSnapshot doc : snap.getDocuments()) {
                    String name   = doc.getString("name");
                    long occ      = doc.getLong("occupancy") != null ? doc.getLong("occupancy") : 0;
                    long maxOcc   = doc.getLong("maxOccupancy") != null ? doc.getLong("maxOccupancy") : 2;

                    Button btn = new Button(this);
                    btn.setTextSize(11);
                    GridLayout.LayoutParams params = new GridLayout.LayoutParams();
                    params.width = 0;
                    params.height = GridLayout.LayoutParams.WRAP_CONTENT;
                    params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
                    params.setMargins(3,3,3,3);
                    btn.setLayoutParams(params);

                    boolean isFull = occ >= maxOcc;
                    boolean isHalf = occ > 0 && occ < maxOcc;
                    boolean canUse = isMotorbike ? !isFull : occ == 0;

                    if (isFull) {
                        btn.setText(name + "\n●"); btn.setBackgroundColor(Color.parseColor("#E53935"));
                        btn.setTextColor(Color.WHITE); btn.setEnabled(false);
                    } else if (isHalf) {
                        btn.setText(name + "\n½"); btn.setBackgroundColor(Color.parseColor("#FF9800"));
                        btn.setTextColor(Color.WHITE);
                        if (!isMotorbike) btn.setEnabled(false);
                    } else {
                        btn.setText(name); btn.setBackgroundColor(Color.parseColor("#43A047"));
                        btn.setTextColor(Color.WHITE);
                    }

                    if (canUse) {
                        btn.setOnClickListener(v -> {
                            if (selectedButton != null)
                                selectedButton.setBackgroundColor(Color.parseColor("#43A047"));
                            selectedBay = name;
                            selectedButton = btn;
                            btn.setBackgroundColor(Color.parseColor("#1565C0"));
                            tvSelectedSpot.setText("Selected: " + name);
                        });
                    }
                    gridSpots.addView(btn);
                }
            });
    }
}

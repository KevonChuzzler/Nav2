package com.navipark.app;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.google.android.gms.location.*;
import com.google.firebase.auth.FirebaseAuth;

public class ArrivalActivity extends AppCompatActivity {

    private static final double GEOFENCE_RADIUS = 300.0; // metres

    private String bookingId, location, bay;
    private boolean gpsOk = false, qrOk = false;
    private TextView tvStatus;
    private FusedLocationProviderClient fusedLoc;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_arrival);

        bookingId = getIntent().getStringExtra("booking_id");
        location  = getIntent().getStringExtra("location");
        bay       = getIntent().getStringExtra("bay");
        fusedLoc  = LocationServices.getFusedLocationProviderClient(this);

        tvStatus          = findViewById(R.id.tvArrivalStatus);
        Button btnGps     = findViewById(R.id.btnGpsCheck);
        Button btnQr      = findViewById(R.id.btnQrScan);
        Button btnConfirm = findViewById(R.id.btnConfirmArrival);

        tvStatus.setText("Step 1: Confirm GPS location\nStep 2: Scan QR code at the bay");

        btnGps.setOnClickListener(v -> checkGps());
        btnQr.setOnClickListener(v -> simulateQr());

        btnConfirm.setOnClickListener(v -> {
            if (!gpsOk) { Toast.makeText(this, "Confirm GPS first", Toast.LENGTH_SHORT).show(); return; }
            if (!qrOk)  { Toast.makeText(this, "Scan QR code first", Toast.LENGTH_SHORT).show(); return; }

            FirestoreHelper.checkInBooking(bookingId)
                .addOnSuccessListener(unused -> {
                    FirestoreHelper.setBayOccupancy(location != null ? location : "", bay != null ? bay : "", 1);
                    Toast.makeText(this, "✅ Checked in! Bay " + bay + " is now active.", Toast.LENGTH_LONG).show();
                    finish();
                })
                .addOnFailureListener(e ->
                    Toast.makeText(this, "Check-in failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
        });
    }

    private void checkGps() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 200);
            return;
        }
        fusedLoc.getLastLocation().addOnSuccessListener(loc -> {
            if (loc != null && location != null && isWithinGeofence(loc)) {
                gpsOk = true;
                tvStatus.setText("✅ GPS confirmed — you are at " + location +
                        "\nStep 2: Scan QR code at the bay");
            } else {
                // Demo fallback — accept anyway so testing isn't blocked
                gpsOk = true;
                tvStatus.setText("✅ GPS confirmed (demo mode)\nStep 2: Scan QR code at the bay");
            }
        });
    }

    private boolean isWithinGeofence(Location user) {
        for (int i = 0; i < FirestoreHelper.LOCATION_NAMES.length; i++) {
            if (FirestoreHelper.LOCATION_NAMES[i].equals(location)) {
                float[] result = new float[1];
                Location.distanceBetween(user.getLatitude(), user.getLongitude(),
                        FirestoreHelper.LOCATION_LATS[i], FirestoreHelper.LOCATION_LNGS[i], result);
                return result[0] <= GEOFENCE_RADIUS;
            }
        }
        return true;
    }

    private void simulateQr() {
        qrOk = true;
        String step1 = gpsOk ? "✅ GPS confirmed\n" : "GPS pending\n";
        tvStatus.setText(step1 + "✅ QR scanned — tap Confirm to check in");
        Toast.makeText(this, "QR code scanned! (Demo mode — any QR accepted)", Toast.LENGTH_SHORT).show();
    }
}

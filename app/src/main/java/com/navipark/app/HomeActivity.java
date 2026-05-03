package com.navipark.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.google.android.gms.location.*;
import com.google.android.gms.maps.*;
import com.google.android.gms.maps.model.*;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.*;

import java.text.SimpleDateFormat;
import java.util.*;

public class HomeActivity extends AppCompatActivity implements OnMapReadyCallback {

    private GoogleMap mMap;
    private FusedLocationProviderClient fusedLocation;
    private FirebaseUser currentUser;

    // Booking card views
    private LinearLayout cardBooking;
    private TextView tvBookingStatus, tvBookingInfo, tvTimeLeft;
    private Button btnArrived, btnReportObstruction;

    private String activeBookingId = "", activeLocation = "", activeBay = "";
    private String activeVehicleClass = "Car";
    private ListenerRegistration bookingListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        currentUser   = FirebaseAuth.getInstance().getCurrentUser();
        fusedLocation = LocationServices.getFusedLocationProviderClient(this);

        if (currentUser == null) {
            startActivity(new Intent(this, WelcomeActivity.class));
            finish(); return;
        }

        // Map fragment
        SupportMapFragment mapFragment = (SupportMapFragment)
                getSupportFragmentManager().findFragmentById(R.id.mapFragment);
        if (mapFragment != null) mapFragment.getMapAsync(this);

        // Booking card
        cardBooking          = findViewById(R.id.cardBooking);
        tvBookingStatus      = findViewById(R.id.tvBookingStatus);
        tvBookingInfo        = findViewById(R.id.tvBookingInfo);
        tvTimeLeft           = findViewById(R.id.tvTimeLeft);
        btnArrived           = findViewById(R.id.btnArrived);
        btnReportObstruction = findViewById(R.id.btnReportObstruction);

        btnArrived.setOnClickListener(v -> {
            Intent i = new Intent(this, ArrivalActivity.class);
            i.putExtra("booking_id", activeBookingId);
            i.putExtra("location", activeLocation);
            i.putExtra("bay", activeBay);
            startActivity(i);
        });

        btnReportObstruction.setOnClickListener(v -> handleObstruction());

        // Bottom nav
        BottomNavigationView nav = findViewById(R.id.bottomNav);
        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_park)     startActivity(new Intent(this, ParkActivity.class));
            else if (id == R.id.nav_history)  startActivity(new Intent(this, BookingHistoryActivity.class));
            else if (id == R.id.nav_navigate) startActivity(new Intent(this, NavigationActivity.class));
            else if (id == R.id.nav_profile)  startActivity(new Intent(this, ProfileActivity.class));
            return true;
        });

        listenForActiveBooking();
    }

    // ── Google Map ────────────────────────────────────────────────────────────

    @Override
    public void onMapReady(GoogleMap googleMap) {
        mMap = googleMap;
        mMap.getUiSettings().setZoomControlsEnabled(true);
        mMap.getUiSettings().setMyLocationButtonEnabled(true);

        // Enable My Location layer
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            mMap.setMyLocationEnabled(true);
            moveToUserLocation();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 100);
        }

        // Drop markers for all 7 NaviPark venues
        for (int i = 0; i < FirestoreHelper.LOCATION_NAMES.length; i++) {
            boolean isValet = FirestoreHelper.IS_VALET_VENUE[i];
            LatLng pos = new LatLng(FirestoreHelper.LOCATION_LATS[i], FirestoreHelper.LOCATION_LNGS[i]);

            BitmapDescriptor icon = isValet
                    ? makeMarkerIcon(Color.parseColor("#FFD700"), "🛎")  // gold for valet
                    : BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE);

            mMap.addMarker(new MarkerOptions()
                    .position(pos)
                    .title(FirestoreHelper.LOCATION_NAMES[i])
                    .snippet(isValet ? "Valet available · Tap to choose" : "Tap to park here")
                    .icon(icon));
        }

        // Marker tap → show park/valet dialog for hotels, go straight to park for others
        mMap.setOnMarkerClickListener(marker -> {
            marker.showInfoWindow();
            String name = marker.getTitle();
            if (name == null) return false;
            for (int i = 0; i < FirestoreHelper.LOCATION_NAMES.length; i++) {
                if (FirestoreHelper.LOCATION_NAMES[i].equals(name)) {
                    if (FirestoreHelper.IS_VALET_VENUE[i]) {
                        showParkOrValetDialog(name);
                    } else {
                        openParkFlow(name);
                    }
                    break;
                }
            }
            return true;
        });

        // Centre map on Mbombela
        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(
                new LatLng(-25.4659, 30.9833), 13f));
    }

    private void moveToUserLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) return;
        fusedLocation.getLastLocation().addOnSuccessListener(loc -> {
            if (loc != null) {
                mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(
                        new LatLng(loc.getLatitude(), loc.getLongitude()), 14f));
            }
        });
    }

    /** Creates a coloured circle marker with an emoji label */
    private BitmapDescriptor makeMarkerIcon(int bgColor, String emoji) {
        int size = 120;
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(bgColor);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, p);
        p.setColor(Color.WHITE);
        p.setTextSize(48);
        p.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(emoji, size / 2f, size / 2f + 16, p);
        return BitmapDescriptorFactory.fromBitmap(bmp);
    }

    // ── Park or Valet dialog ─────────────────────────────────────────────────

    private void showParkOrValetDialog(String locationName) {
        new AlertDialog.Builder(this)
                .setTitle(locationName)
                .setMessage("How would you like to arrive?")
                .setPositiveButton("🚗  Park Myself", (d, w) -> openParkFlow(locationName))
                .setNeutralButton("🛎  Valet Service", (d, w) -> openValetFlow(locationName))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openParkFlow(String locationName) {
        checkPenaltyThenProceed(() -> {
            Intent i = new Intent(this, SpotSelectionActivity.class);
            i.putExtra("selected_location", locationName);
            startActivity(i);
        });
    }

    private void openValetFlow(String locationName) {
        checkPenaltyThenProceed(() -> {
            Intent i = new Intent(this, ValetActivity.class);
            i.putExtra("valet_location", locationName);
            startActivity(i);
        });
    }

    private void checkPenaltyThenProceed(Runnable action) {
        FirestoreHelper.getUnpaidPenalties(currentUser.getUid())
            .addOnSuccessListener(snap -> {
                if (!snap.isEmpty()) {
                    DocumentSnapshot pen = snap.getDocuments().get(0);
                    long penaltyStart = pen.getLong("penaltyStartMs");
                    long elapsed = System.currentTimeMillis() - penaltyStart;
                    long blocks  = elapsed / (10 * 60000L);
                    double amount = (blocks + 1) * FirestoreHelper.PENALTY_RATE;
                    new AlertDialog.Builder(this)
                        .setTitle("⚠ Unpaid Overstay Penalty")
                        .setMessage("You have an unpaid penalty of R" +
                                String.format("%.2f", amount) +
                                ". Please settle it before making a new booking.")
                        .setPositiveButton("Pay Now", (d, w) -> {
                            Intent i = new Intent(this, PaymentActivity.class);
                            i.putExtra("totalPrice", (int) Math.ceil(amount));
                            i.putExtra("isPenalty", true);
                            startActivity(i);
                        })
                        .setNegativeButton("Cancel", null).show();
                } else {
                    action.run();
                }
            });
    }

    // ── Active booking real-time listener ─────────────────────────────────────

    private void listenForActiveBooking() {
        long now = System.currentTimeMillis();
        bookingListener = FirestoreHelper.getDb()
            .collection(FirestoreHelper.COL_BOOKINGS)
            .whereEqualTo("uid", currentUser.getUid())
            .whereGreaterThan("endTimeMs", now)
            .orderBy("endTimeMs", Query.Direction.ASCENDING)
            .limit(1)
            .addSnapshotListener((snap, e) -> {
                if (e != null || snap == null || snap.isEmpty()) {
                    cardBooking.setVisibility(View.GONE); return;
                }
                DocumentSnapshot doc = snap.getDocuments().get(0);
                updateBookingCard(doc);
            });
    }

    private void updateBookingCard(DocumentSnapshot doc) {
        activeBookingId    = doc.getId();
        activeLocation     = doc.getString("location");
        activeBay          = doc.getString("bay");
        activeVehicleClass = doc.getString("vehicleClass");
        if (activeVehicleClass == null) activeVehicleClass = "Car";
        if (activeLocation == null) activeLocation = "";
        if (activeBay == null) activeBay = "";

        long endMs    = doc.getLong("endTimeMs");
        long startMs  = doc.getLong("startTimeMs");
        Boolean ci    = doc.getBoolean("checkedIn");
        String status = doc.getString("status");
        long penaltyStart = doc.getLong("penaltyStartMs") != null
                ? doc.getLong("penaltyStartMs") : 0L;

        cardBooking.setVisibility(View.VISIBLE);
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM HH:mm", Locale.getDefault());
        tvBookingInfo.setText(activeLocation + " · Bay " + activeBay +
                "\n" + sdf.format(new Date(startMs)) + " → " + sdf.format(new Date(endMs)));

        long now = System.currentTimeMillis();
        if ("penalty".equals(status) && penaltyStart > 0) {
            long blocks = (now - penaltyStart) / (10 * 60000L);
            double penalty = (blocks + 1) * FirestoreHelper.PENALTY_RATE;
            tvBookingStatus.setText("⚠ OVERSTAY PENALTY");
            tvTimeLeft.setText("Penalty: R" + String.format("%.2f", penalty));
            btnArrived.setVisibility(View.GONE);
            btnReportObstruction.setVisibility(View.GONE);
        } else if (Boolean.TRUE.equals(ci)) {
            long minsLeft = (endMs - now) / 60000;
            tvBookingStatus.setText("🟢 ACTIVE");
            tvTimeLeft.setText(minsLeft + " min remaining");
            btnArrived.setVisibility(View.GONE);
            btnReportObstruction.setVisibility(View.VISIBLE);
        } else {
            long minsUntil = (startMs - now) / 60000;
            tvBookingStatus.setText("🔵 UPCOMING");
            tvTimeLeft.setText(minsUntil > 0 ? "Starts in " + minsUntil + " min" : "Ready to check in");
            btnArrived.setVisibility(View.VISIBLE);
            btnReportObstruction.setVisibility(View.GONE);
        }
    }

    private void handleObstruction() {
        boolean isMoto = "Motorbike".equalsIgnoreCase(activeVehicleClass);
        FirestoreHelper.findNearbyBay(activeLocation, activeBay, isMoto)
            .addOnSuccessListener(snap -> {
                String newBay = null;
                for (DocumentSnapshot d : snap.getDocuments()) {
                    String name = d.getString("name");
                    if (name != null && !name.equals(activeBay)) { newBay = name; break; }
                }
                if (newBay == null) {
                    Toast.makeText(this, "No nearby bays available. Admin has been notified.",
                            Toast.LENGTH_LONG).show();
                } else {
                    final String finalBay = newBay;
                    FirestoreHelper.reportObstruction(currentUser.getUid(),
                            activeLocation, activeBay, finalBay);
                    // Update booking bay
                    Map<String, Object> upd = new HashMap<>();
                    upd.put("bay", finalBay);
                    FirestoreHelper.getDb().collection(FirestoreHelper.COL_BOOKINGS)
                            .document(activeBookingId).update(upd);
                    Toast.makeText(this, "New bay assigned: " + finalBay, Toast.LENGTH_LONG).show();
                }
            });
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        super.onRequestPermissionsResult(req, perms, results);
        if (req == 100 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            if (mMap != null) {
                if (ActivityCompat.checkSelfPermission(this,
                        Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    mMap.setMyLocationEnabled(true);
                    moveToUserLocation();
                }
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (bookingListener != null) bookingListener.remove();
    }
}

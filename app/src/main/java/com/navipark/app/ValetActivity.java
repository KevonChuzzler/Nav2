package com.navipark.app;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

public class ValetActivity extends AppCompatActivity {

    private FirebaseUser user;
    private String preselectedLocation = null;
    private String selectedLocation = "The Capital Inn";
    private Calendar arrivalCal = Calendar.getInstance();
    private boolean hasActiveSession = false;
    private String activeSessionId = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_valet);

        user = FirebaseAuth.getInstance().getCurrentUser();
        preselectedLocation = getIntent().getStringExtra("valet_location");

        TextView  tvInfo       = findViewById(R.id.tvValetInfo);
        Button    btnPickTime  = findViewById(R.id.btnValetPickTime);
        Button    btnBook      = findViewById(R.id.btnValetBook);
        Button    btnRequestCar= findViewById(R.id.btnRequestCar);
        Spinner   spnLocation  = findViewById(R.id.spnValetLocation);

        // If launched from map with a pre-selected hotel, lock the spinner
        if (preselectedLocation != null) {
            String[] hotels = {"The Capital Inn", "Protea Hotel"};
            int pos = preselectedLocation.contains("Protea") ? 1 : 0;
            spnLocation.setSelection(pos);
            selectedLocation = preselectedLocation;
            spnLocation.setEnabled(false);
        }

        spnLocation.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                selectedLocation = p.getItemAtPosition(pos).toString();
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });

        // Check for active valet session
        FirestoreHelper.getActiveValetSession(user.getUid())
            .addOnSuccessListener(snap -> {
                if (!snap.isEmpty()) {
                    hasActiveSession = true;
                    DocumentSnapshot doc = snap.getDocuments().get(0);
                    activeSessionId = doc.getId();
                    boolean handover = Boolean.TRUE.equals(doc.getBoolean("handoverDone"));
                    tvInfo.setText("Active valet session at " + doc.getString("location") +
                            (handover ? "\n✅ Car is with valet." : "\n⏳ Awaiting valet handover."));
                    btnBook.setEnabled(false);
                    btnRequestCar.setEnabled(handover);
                } else {
                    tvInfo.setText("Valet service: R100/hr\nR100 deposit covers the first hour.\nSelect a hotel and arrival time.");
                    btnRequestCar.setEnabled(false);
                }
            });

        btnPickTime.setOnClickListener(v ->
            new DatePickerDialog(this, (view, y, m, d) -> {
                arrivalCal.set(y, m, d);
                new TimePickerDialog(this, (tv2, h, min) -> {
                    arrivalCal.set(Calendar.HOUR_OF_DAY, h);
                    arrivalCal.set(Calendar.MINUTE, min);
                    btnPickTime.setText(d + "/" + (m+1) + "/" + y + " " +
                            h + ":" + String.format("%02d", min));
                }, arrivalCal.get(Calendar.HOUR_OF_DAY), arrivalCal.get(Calendar.MINUTE), true).show();
            }, arrivalCal.get(Calendar.YEAR), arrivalCal.get(Calendar.MONTH),
               arrivalCal.get(Calendar.DAY_OF_MONTH)).show());

        btnBook.setOnClickListener(v -> {
            Intent i = new Intent(this, PaymentActivity.class);
            i.putExtra("totalPrice", (int) FirestoreHelper.VALET_DEPOSIT);
            i.putExtra("isValetDeposit", true);
            i.putExtra("valetLocation", selectedLocation);
            i.putExtra("valetArrivalMs", arrivalCal.getTimeInMillis());
            startActivity(i);
        });

        btnRequestCar.setOnClickListener(v -> {
            // Calculate balance due
            FirestoreHelper.getDb().collection(FirestoreHelper.COL_VALET)
                .document(activeSessionId).get()
                .addOnSuccessListener(doc -> {
                    long startMs = doc.getLong("startTimeMs") != null ? doc.getLong("startTimeMs") : 0;
                    double hours = (System.currentTimeMillis() - startMs) / 3600000.0;
                    double total = hours * FirestoreHelper.RATE_VALET;
                    double balance = Math.max(0, total - FirestoreHelper.VALET_DEPOSIT);

                    Map<String, Object> upd = new HashMap<>();
                    upd.put("carRequested", true);
                    upd.put("endTimeMs", System.currentTimeMillis());
                    upd.put("totalPaid", balance);
                    FirestoreHelper.getDb().collection(FirestoreHelper.COL_VALET)
                        .document(activeSessionId).update(upd);

                    if (balance > 0) {
                        Intent i = new Intent(this, PaymentActivity.class);
                        i.putExtra("totalPrice", (int) Math.ceil(balance));
                        startActivity(i);
                    } else {
                        Toast.makeText(this, "🚗 Car retrieval requested! Valet is on the way.",
                                Toast.LENGTH_LONG).show();
                        finish();
                    }
                });
        });
    }
}

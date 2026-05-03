package com.navipark.app;

import android.content.Intent;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.*;

public class BookingHistoryActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_booking_history);

        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        ListView lv = findViewById(R.id.lvHistory);

        ArrayList<String> items     = new ArrayList<>();
        ArrayList<String> locations = new ArrayList<>();
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, items);
        lv.setAdapter(adapter);

        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault());

        FirestoreHelper.getPastBookings(uid).addOnSuccessListener(snap -> {
            if (snap.isEmpty()) {
                items.add("No booking history yet."); adapter.notifyDataSetChanged(); return;
            }
            for (DocumentSnapshot doc : snap.getDocuments()) {
                String loc = doc.getString("location");
                String bay = doc.getString("bay");
                Long startMs = doc.getLong("startTimeMs");
                Double price = doc.getDouble("totalPrice");
                String status = doc.getString("status");

                items.add((loc != null ? loc : "?") + " · Bay " + (bay != null ? bay : "?") +
                        "\n" + (startMs != null ? sdf.format(new Date(startMs)) : "") +
                        " · R" + (price != null ? String.format("%.2f", price) : "0") +
                        " · " + (status != null ? status.toUpperCase() : ""));
                locations.add(loc != null ? loc : "");
            }
            adapter.notifyDataSetChanged();
        });

        lv.setOnItemClickListener((p, v, pos, id) -> {
            if (pos < locations.size() && !locations.get(pos).isEmpty()) {
                Intent i = new Intent(this, SpotSelectionActivity.class);
                i.putExtra("selected_location", locations.get(pos));
                startActivity(i);
            }
        });
    }
}

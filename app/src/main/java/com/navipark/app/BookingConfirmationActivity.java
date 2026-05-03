package com.navipark.app;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class BookingConfirmationActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_booking_confirmation);

        TextView tvLocation = findViewById(R.id.tvOrderLocation);
        TextView tvSpot     = findViewById(R.id.tvOrderSpot);
        TextView tvDate     = findViewById(R.id.tvOrderDate);
        TextView tvTime     = findViewById(R.id.tvOrderTime);
        TextView tvDuration = findViewById(R.id.tvOrderDuration);
        TextView tvTotal    = findViewById(R.id.tvOrderTotal);
        Button   btnHome    = findViewById(R.id.btnBackToHome);

        String location = getIntent().getStringExtra("location");
        String spot     = getIntent().getStringExtra("spot");
        String date     = getIntent().getStringExtra("date");
        String time     = getIntent().getStringExtra("time");
        String duration = getIntent().getStringExtra("duration");
        int    total    = getIntent().getIntExtra("totalPrice", 0);

        tvLocation.setText("Location: " + (location != null ? location : "N/A"));
        tvSpot.setText("Bay: " + (spot != null ? spot : "N/A"));
        tvDate.setText("Date: " + (date != null ? date : "N/A"));
        tvTime.setText("Time: " + (time != null ? time : "N/A"));
        tvDuration.setText("Duration: " + (duration != null ? duration : "N/A"));
        tvTotal.setText("Total Paid: R" + total + ".00");

        btnHome.setOnClickListener(v -> {
            startActivity(new Intent(this, HomeActivity.class)
                    .setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
        });
    }

    @Override
    public void onBackPressed() {
        startActivity(new Intent(this, HomeActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
    }
}

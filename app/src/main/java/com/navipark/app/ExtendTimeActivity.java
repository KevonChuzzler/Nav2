package com.navipark.app;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class ExtendTimeActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_extend_time);

        SharedPreferences prefs = getSharedPreferences("SecureXPrefs", MODE_PRIVATE);
        String email = prefs.getString("email", "");

        // Determine rate from user's primary vehicle
        DatabaseHelper db = new DatabaseHelper(this);
        boolean isMoto = false;
        android.database.Cursor c = db.getCars(email);
        if (c.moveToFirst()) {
            String vc = c.getString(c.getColumnIndexOrThrow("vehicle_class"));
            isMoto = "Motorbike".equalsIgnoreCase(vc);
        }
        c.close();

        int rate = (int)(isMoto ? DatabaseHelper.RATE_MOTORBIKE : DatabaseHelper.RATE_CAR_LDV);

        TextView tvMsg = findViewById(R.id.tvExtendMessage);
        tvMsg.setText("Extend 1 hour for R" + rate + ".00?");

        Button btnExtend   = findViewById(R.id.btnExtend1Hour);
        Button btnNoThanks = findViewById(R.id.btnNoThanks);

        btnExtend.setText("Extend 1 Hour (+ R" + rate + ".00)");

        btnExtend.setOnClickListener(v -> {
            Intent i = new Intent(this, PaymentActivity.class);
            i.putExtra("totalPrice", rate);
            startActivity(i);
            finish();
        });

        btnNoThanks.setOnClickListener(v -> {
            Toast.makeText(this, "Please vacate the spot soon.", Toast.LENGTH_SHORT).show();
            finish();
        });
    }
}

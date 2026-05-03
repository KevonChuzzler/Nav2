package com.navipark.app;

import android.content.Intent;
import android.os.Bundle;
import android.webkit.*;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

public class PaymentActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_payment);

        WebView wv       = findViewById(R.id.webView);
        int total        = getIntent().getIntExtra("totalPrice", 0);
        boolean isPenalty = getIntent().getBooleanExtra("isPenalty", false);
        boolean isValet   = getIntent().getBooleanExtra("isValetDeposit", false);
        String valetLoc   = getIntent().getStringExtra("valetLocation");
        long valetArrMs   = getIntent().getLongExtra("valetArrivalMs", 0);
        String bookingId  = getIntent().getStringExtra("bookingId");
        String date       = getIntent().getStringExtra("date");
        String time       = getIntent().getStringExtra("time");
        String duration   = getIntent().getStringExtra("duration");
        String location   = getIntent().getStringExtra("location");
        String spot       = getIntent().getStringExtra("spot");

        String itemName = isPenalty ? "NaviPark Overstay Penalty" :
                          isValet   ? "NaviPark Valet Deposit"    :
                                      "NaviPark Parking";

        wv.getSettings().setJavaScriptEnabled(true);
        wv.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                if (url != null && url.contains("return")) {
                    Toast.makeText(PaymentActivity.this, "✅ Payment Successful!", Toast.LENGTH_LONG).show();
                    String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();

                    if (isPenalty) {
                        FirestoreHelper.markPenaltyPaid(uid);
                        startActivity(new Intent(PaymentActivity.this, HomeActivity.class)
                                .setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
                    } else if (isValet) {
                        FirestoreHelper.createValetSession(uid,
                                valetLoc != null ? valetLoc : "", valetArrMs);
                        startActivity(new Intent(PaymentActivity.this, HomeActivity.class)
                                .setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
                    } else {
                        Intent i = new Intent(PaymentActivity.this, BookingConfirmationActivity.class);
                        i.putExtra("date", date); i.putExtra("time", time);
                        i.putExtra("duration", duration); i.putExtra("location", location);
                        i.putExtra("spot", spot); i.putExtra("totalPrice", total);
                        i.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                        startActivity(i);
                    }
                    finish();
                }
            }
        });

        // PayFast sandbox
        String html = "<html><body>" +
                "<form id='pf' action='https://sandbox.payfast.co.za/eng/process' method='post'>" +
                "<input type='hidden' name='merchant_id' value='10000100'>" +
                "<input type='hidden' name='merchant_key' value='46f0cd694581a'>" +
                "<input type='hidden' name='return_url' value='https://navipark.app/return'>" +
                "<input type='hidden' name='cancel_url' value='https://navipark.app/cancel'>" +
                "<input type='hidden' name='amount' value='" + total + ".00'>" +
                "<input type='hidden' name='item_name' value='" + itemName + "'>" +
                "</form><script>document.getElementById('pf').submit();</script></body></html>";
        wv.loadData(html, "text/html", "UTF-8");
    }
}

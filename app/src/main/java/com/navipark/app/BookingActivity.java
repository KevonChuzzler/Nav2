package com.navipark.app;

import android.app.AlarmManager;
import android.app.DatePickerDialog;
import android.app.PendingIntent;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

import java.util.Calendar;

public class BookingActivity extends AppCompatActivity {

    private boolean dateSelected = false, timeSelected = false;
    private String selectedDate = "", selectedTime = "";
    private Calendar bookingCalendar = Calendar.getInstance();
    private String selectedLocation = "", selectedBay = "", vehicleClass = "Car";
    private boolean isMotorbike = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_booking);

        selectedLocation = getIntent().getStringExtra("selected_location");
        selectedBay      = getIntent().getStringExtra("selected_bay");
        vehicleClass     = getIntent().getStringExtra("vehicle_class");
        isMotorbike      = getIntent().getBooleanExtra("is_motorbike", false);

        if (selectedLocation == null) selectedLocation = "";
        if (selectedBay == null)      selectedBay = "";
        if (vehicleClass == null)     vehicleClass = "Car";

        double ratePerHour = isMotorbike ? FirestoreHelper.RATE_MOTORBIKE : FirestoreHelper.RATE_CAR_LDV;

        TextView tvBay     = findViewById(R.id.tvSelectedBay);
        TextView tvRate    = findViewById(R.id.tvRateInfo);
        Button btnDate     = findViewById(R.id.btnSelectDate);
        Button btnTime     = findViewById(R.id.btnSelectTime);
        Spinner spnDuration = findViewById(R.id.spnDuration);
        Button btnConfirm  = findViewById(R.id.btnConfirmBooking);

        tvBay.setText("Location: " + selectedLocation + " · Bay " + selectedBay);
        tvRate.setText("Rate: R" + (int) ratePerHour + "/hr (" +
                (isMotorbike ? "Motorbike" : "Car/LDV") + ")");

        btnDate.setOnClickListener(v ->
            new DatePickerDialog(this, (view, y, m, d) -> {
                bookingCalendar.set(y, m, d);
                selectedDate = d + "/" + (m+1) + "/" + y;
                dateSelected = true;
                btnDate.setText(selectedDate);
            }, bookingCalendar.get(Calendar.YEAR),
               bookingCalendar.get(Calendar.MONTH),
               bookingCalendar.get(Calendar.DAY_OF_MONTH)).show());

        btnTime.setOnClickListener(v -> {
            if (!dateSelected) { Toast.makeText(this, "Select a date first", Toast.LENGTH_SHORT).show(); return; }
            new TimePickerDialog(this, (view, h, min) -> {
                min = min < 30 ? 0 : 30; // snap to 30-min
                bookingCalendar.set(Calendar.HOUR_OF_DAY, h);
                bookingCalendar.set(Calendar.MINUTE, min);
                selectedTime = h + ":" + String.format("%02d", min);
                timeSelected = true;
                btnTime.setText(selectedTime);
            }, bookingCalendar.get(Calendar.HOUR_OF_DAY), bookingCalendar.get(Calendar.MINUTE), true).show();
        });

        btnConfirm.setOnClickListener(v -> {
            if (!dateSelected) { Toast.makeText(this, "Choose a date", Toast.LENGTH_SHORT).show(); return; }
            if (!timeSelected) { Toast.makeText(this, "Choose a time", Toast.LENGTH_SHORT).show(); return; }
            if (bookingCalendar.before(Calendar.getInstance())) {
                Toast.makeText(this, "Cannot book in the past", Toast.LENGTH_SHORT).show(); return;
            }

            String dur = spnDuration.getSelectedItem().toString();
            int durationMins = parseDuration(dur);
            double totalPrice = durationMins / 60.0 * ratePerHour;
            long startMs = bookingCalendar.getTimeInMillis();
            long endMs   = startMs + (durationMins * 60000L);

            String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();

            FirestoreHelper.addBooking(uid, selectedLocation, selectedBay,
                    vehicleClass, startMs, endMs, totalPrice)
                .addOnSuccessListener(ref -> {
                    scheduleReminders(durationMins, ref.getId());
                    // Update bay occupancy optimistically
                    FirestoreHelper.setBayOccupancy(selectedLocation, selectedBay, 1);

                    Intent i = new Intent(this, PaymentActivity.class);
                    i.putExtra("date", selectedDate);
                    i.putExtra("time", selectedTime);
                    i.putExtra("duration", dur);
                    i.putExtra("location", selectedLocation);
                    i.putExtra("spot", selectedBay);
                    i.putExtra("totalPrice", (int) Math.round(totalPrice));
                    i.putExtra("bookingId", ref.getId());
                    startActivity(i);
                })
                .addOnFailureListener(e ->
                    Toast.makeText(this, "Booking failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
        });
    }

    private int parseDuration(String s) {
        switch (s) {
            case "30 minutes": return 30;  case "1 hour":    return 60;
            case "1.5 hours":  return 90;  case "2 hours":   return 120;
            case "2.5 hours":  return 150; case "3 hours":   return 180;
            default: return 30;
        }
    }

    private void scheduleReminders(int durationMins, String bookingId) {
        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Calendar end   = (Calendar) bookingCalendar.clone();
        end.add(Calendar.MINUTE, durationMins);
        Calendar r15   = (Calendar) end.clone(); r15.add(Calendar.MINUTE, -15);
        Calendar r5    = (Calendar) end.clone(); r5.add(Calendar.MINUTE, -5);
        Calendar grace = (Calendar) end.clone(); grace.add(Calendar.MINUTE, FirestoreHelper.GRACE_MINUTES);
        if (durationMins > 15)
            setAlarm(am, r15.getTimeInMillis(), 1, "Parking ends in 15 minutes", false, bookingId);
        setAlarm(am, r5.getTimeInMillis(), 2, "Parking ends in 5 minutes! Extend?", true, bookingId);
        setAlarm(am, grace.getTimeInMillis(), 3, "Grace period over — overstay penalty started", false, bookingId);
    }

    private void setAlarm(AlarmManager am, long triggerMs, int reqCode,
                          String msg, boolean extendable, String bookingId) {
        Intent i = new Intent(this, NotificationReceiver.class);
        i.putExtra("message", msg);
        i.putExtra("notificationId", reqCode);
        i.putExtra("isExtendable", extendable);
        i.putExtra("bookingId", bookingId);
        PendingIntent pi = PendingIntent.getBroadcast(this, reqCode, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi);
        else
            am.setExact(AlarmManager.RTC_WAKEUP, triggerMs, pi);
    }
}

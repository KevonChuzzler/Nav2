package com.navipark.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.net.Uri;
import android.os.Bundle;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.google.android.gms.location.*;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.storage.*;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class OnboardingProfileActivity extends AppCompatActivity {

    private ImageView imgProfilePic;
    private EditText etCity;
    private Uri profilePicUri = null;
    private FirebaseUser user;
    private FusedLocationProviderClient fusedLoc;

    private final ActivityResultLauncher<String> pickImage =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) { imgProfilePic.setImageURI(uri); profilePicUri = uri; }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding_profile);

        user      = FirebaseAuth.getInstance().getCurrentUser();
        fusedLoc  = LocationServices.getFusedLocationProviderClient(this);

        imgProfilePic         = findViewById(R.id.imgProfilePic);
        EditText etName       = findViewById(R.id.etName);
        EditText etSurname    = findViewById(R.id.etSurname);
        etCity                = findViewById(R.id.etCity);
        EditText etPhone      = findViewById(R.id.etPhone);
        EditText etEmailField = findViewById(R.id.etEmail);
        Button btnDetectCity  = findViewById(R.id.btnDetectCity);
        Button btnPickPhoto   = findViewById(R.id.btnPickPhoto);
        Button btnNext        = findViewById(R.id.btnNext);

        if (user != null) etEmailField.setText(user.getEmail());

        btnPickPhoto.setOnClickListener(v -> pickImage.launch("image/*"));
        btnDetectCity.setOnClickListener(v -> detectCity());

        btnNext.setOnClickListener(v -> {
            String name    = etName.getText().toString().trim();
            String surname = etSurname.getText().toString().trim();
            String city    = etCity.getText().toString().trim();
            String phone   = etPhone.getText().toString().trim();

            if (name.isEmpty() || surname.isEmpty() || city.isEmpty() || phone.isEmpty()) {
                Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show();
                return;
            }
            if (user == null) return;

            if (profilePicUri != null) {
                uploadPhotoThenSave(name, surname, city, phone);
            } else {
                saveProfile(name, surname, city, phone, "");
            }
        });
    }

    private void uploadPhotoThenSave(String name, String surname, String city, String phone) {
        StorageReference ref = FirebaseStorage.getInstance().getReference()
                .child("profile_pics/" + user.getUid() + "/" + UUID.randomUUID() + ".jpg");
        ref.putFile(profilePicUri)
            .continueWithTask(t -> ref.getDownloadUrl())
            .addOnSuccessListener(uri -> saveProfile(name, surname, city, phone, uri.toString()))
            .addOnFailureListener(e -> saveProfile(name, surname, city, phone, ""));
    }

    private void saveProfile(String name, String surname, String city, String phone, String picUrl) {
        FirestoreHelper.saveUser(user.getUid(), user.getEmail(), name, surname, phone, city)
            .addOnSuccessListener(v -> {
                if (!picUrl.isEmpty()) {
                    java.util.Map<String, Object> upd = new java.util.HashMap<>();
                    upd.put("profilePic", picUrl);
                    FirestoreHelper.updateUserProfile(user.getUid(), upd);
                }
                startActivity(new Intent(this, OnboardingCarActivity.class));
                finish();
            });
    }

    private void detectCity() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 101);
            return;
        }
        fusedLoc.getLastLocation().addOnSuccessListener(loc -> {
            if (loc != null) {
                try {
                    Geocoder gc = new Geocoder(this, Locale.getDefault());
                    List<Address> addrs = gc.getFromLocation(loc.getLatitude(), loc.getLongitude(), 1);
                    if (addrs != null && !addrs.isEmpty()) {
                        etCity.setText(addrs.get(0).getLocality());
                        return;
                    }
                } catch (Exception ignored) {}
            }
            Toast.makeText(this, "Could not detect city. Enter manually.", Toast.LENGTH_SHORT).show();
        });
    }
}

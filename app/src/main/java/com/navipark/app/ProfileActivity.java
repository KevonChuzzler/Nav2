package com.navipark.app;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ProfileActivity extends AppCompatActivity {

    private FirebaseUser user;
    private ImageView imgProfile;
    private Uri newProfilePicUri = null;

    private final ActivityResultLauncher<String> pickImage =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) { imgProfile.setImageURI(uri); newProfilePicUri = uri; }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        user      = FirebaseAuth.getInstance().getCurrentUser();
        imgProfile         = findViewById(R.id.imgProfilePic);
        EditText etEmail   = findViewById(R.id.etProfileEmail);
        EditText etPhone   = findViewById(R.id.etProfilePhone);
        EditText etName    = findViewById(R.id.etProfileName);
        EditText etCity    = findViewById(R.id.etProfileCity);
        Button btnSave     = findViewById(R.id.btnSaveProfile);
        Button btnChangePic= findViewById(R.id.btnChangeProfilePic);
        Button btnGarage   = findViewById(R.id.btnManageGarage);
        Button btnLogout   = findViewById(R.id.btnLogout);

        if (user != null) etEmail.setText(user.getEmail());

        // Load profile data from Firestore
        FirestoreHelper.getUser(user.getUid()).addOnSuccessListener(doc -> {
            if (doc.exists()) {
                etPhone.setText(doc.getString("phone"));
                etName.setText(doc.getString("name") + " " +
                        (doc.getString("surname") != null ? doc.getString("surname") : ""));
                etCity.setText(doc.getString("city"));
                String pic = doc.getString("profilePic");
                if (pic != null && !pic.isEmpty()) {
                    Glide.with(this).load(pic).circleCrop().into(imgProfile);
                }
            }
        });

        btnChangePic.setOnClickListener(v -> pickImage.launch("image/*"));

        btnSave.setOnClickListener(v -> {
            if (newProfilePicUri != null) {
                StorageReference ref = FirebaseStorage.getInstance().getReference()
                        .child("profile_pics/" + user.getUid() + "/" + UUID.randomUUID() + ".jpg");
                ref.putFile(newProfilePicUri)
                    .continueWithTask(t -> ref.getDownloadUrl())
                    .addOnSuccessListener(uri -> saveProfile(etName, etPhone, etCity, uri.toString()))
                    .addOnFailureListener(e -> saveProfile(etName, etPhone, etCity, null));
            } else {
                saveProfile(etName, etPhone, etCity, null);
            }
        });

        btnGarage.setOnClickListener(v -> startActivity(new Intent(this, MyCarsActivity.class)));

        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(this, WelcomeActivity.class)
                    .setFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK));
        });
    }

    private void saveProfile(EditText etName, EditText etPhone, EditText etCity, String picUrl) {
        Map<String, Object> updates = new HashMap<>();
        String fullName = etName.getText().toString().trim();
        String[] parts  = fullName.split(" ", 2);
        updates.put("name", parts[0]);
        updates.put("surname", parts.length > 1 ? parts[1] : "");
        updates.put("phone", etPhone.getText().toString().trim());
        updates.put("city", etCity.getText().toString().trim());
        if (picUrl != null) updates.put("profilePic", picUrl);

        FirestoreHelper.updateUserProfile(user.getUid(), updates)
            .addOnSuccessListener(v -> Toast.makeText(this, "Profile updated!", Toast.LENGTH_SHORT).show())
            .addOnFailureListener(e -> Toast.makeText(this, "Update failed", Toast.LENGTH_SHORT).show());
    }
}

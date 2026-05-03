package com.navipark.app;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.storage.*;

import java.util.UUID;

public class OnboardingCarActivity extends AppCompatActivity {

    private Uri carPhotoUri = null;
    private ImageView imgCarPhoto;
    private FirebaseUser user;

    private final ActivityResultLauncher<String> pickCarPhoto =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) { imgCarPhoto.setImageURI(uri); carPhotoUri = uri; }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding_car);

        user = FirebaseAuth.getInstance().getCurrentUser();

        EditText etMake    = findViewById(R.id.etMake);
        EditText etModel   = findViewById(R.id.etModel);
        EditText etYear    = findViewById(R.id.etYear);
        EditText etColor   = findViewById(R.id.etColor);
        EditText etPlate   = findViewById(R.id.etPlate);
        Spinner  spnType   = findViewById(R.id.spnType);
        RadioGroup rgClass = findViewById(R.id.rgVehicleClass);
        imgCarPhoto        = findViewById(R.id.imgCarPhoto);
        Button btnPickCarPhoto = findViewById(R.id.btnPickCarPhoto);
        Button btnAddAnother  = findViewById(R.id.btnAddAnother);
        Button btnFinish      = findViewById(R.id.btnFinish);

        btnPickCarPhoto.setOnClickListener(v -> pickCarPhoto.launch("image/*"));

        btnAddAnother.setOnClickListener(v ->
            saveCar(etMake, etModel, etYear, etColor, etPlate, spnType, rgClass, false));

        btnFinish.setOnClickListener(v ->
            saveCar(etMake, etModel, etYear, etColor, etPlate, spnType, rgClass, true));
    }

    private void saveCar(EditText make, EditText model, EditText year, EditText color,
                         EditText plate, Spinner type, RadioGroup rgClass, boolean finish) {
        String makeStr  = make.getText().toString().trim();
        String plateStr = plate.getText().toString().trim();
        if (makeStr.isEmpty() || plateStr.isEmpty()) {
            Toast.makeText(this, "Make and plate are required", Toast.LENGTH_SHORT).show(); return;
        }
        int selId = rgClass.getCheckedRadioButtonId();
        String vc = "Car";
        if (selId != -1) { RadioButton rb = findViewById(selId); vc = rb.getText().toString(); }

        final String finalVc = vc;
        if (carPhotoUri != null) {
            StorageReference ref = FirebaseStorage.getInstance().getReference()
                    .child("car_pics/" + user.getUid() + "/" + UUID.randomUUID() + ".jpg");
            ref.putFile(carPhotoUri)
                .continueWithTask(t -> ref.getDownloadUrl())
                .addOnSuccessListener(uri -> doSave(make, model, year, color, plate, type, finalVc, uri.toString(), finish))
                .addOnFailureListener(e -> doSave(make, model, year, color, plate, type, finalVc, "", finish));
        } else {
            doSave(make, model, year, color, plate, type, vc, "", finish);
        }
    }

    private void doSave(EditText make, EditText model, EditText year, EditText color,
                        EditText plate, Spinner type, String vc, String photoUrl, boolean goFinish) {
        FirestoreHelper.addVehicle(user.getUid(),
                make.getText().toString(), model.getText().toString(),
                color.getText().toString(), plate.getText().toString(),
                year.getText().toString(), type.getSelectedItem().toString(),
                vc, photoUrl)
            .addOnSuccessListener(ref -> {
                Toast.makeText(this, "Vehicle saved!", Toast.LENGTH_SHORT).show();
                if (goFinish) {
                    startActivity(new Intent(this, HomeActivity.class));
                    finish();
                } else {
                    make.setText(""); model.setText(""); year.setText("");
                    color.setText(""); plate.setText(""); carPhotoUri = null;
                    imgCarPhoto.setImageResource(android.R.drawable.ic_menu_camera);
                }
            });
    }
}

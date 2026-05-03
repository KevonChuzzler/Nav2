package com.navipark.app;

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

import java.util.ArrayList;
import java.util.UUID;

public class MyCarsActivity extends AppCompatActivity {

    private FirebaseUser user;
    private ArrayList<String> carsList = new ArrayList<>();
    private ArrayList<String> carIds   = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private ImageView imgCarPhoto;
    private Uri carPhotoUri = null;

    private final ActivityResultLauncher<String> pickPhoto =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) { imgCarPhoto.setImageURI(uri); carPhotoUri = uri; }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_cars);

        user    = FirebaseAuth.getInstance().getCurrentUser();
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, carsList);

        ListView lvCars    = findViewById(R.id.lvCars);
        EditText etMake    = findViewById(R.id.etMake);
        EditText etModel   = findViewById(R.id.etModel);
        EditText etYear    = findViewById(R.id.etYear);
        EditText etColor   = findViewById(R.id.etColor);
        EditText etPlate   = findViewById(R.id.etPlate);
        Spinner  spnType   = findViewById(R.id.spnType);
        RadioGroup rgClass = findViewById(R.id.rgVehicleClass);
        imgCarPhoto        = findViewById(R.id.imgCarPhoto);
        Button btnPickPhoto= findViewById(R.id.btnPickCarPhoto);
        Button btnAdd      = findViewById(R.id.btnAddCar);

        lvCars.setAdapter(adapter);
        loadCars();

        btnPickPhoto.setOnClickListener(v -> pickPhoto.launch("image/*"));

        btnAdd.setOnClickListener(v -> {
            String make  = etMake.getText().toString().trim();
            String plate = etPlate.getText().toString().trim();
            if (make.isEmpty() || plate.isEmpty()) {
                Toast.makeText(this, "Make and plate required", Toast.LENGTH_SHORT).show(); return;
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
                    .addOnSuccessListener(uri -> doAdd(etMake, etModel, etYear, etColor, etPlate, spnType, finalVc, uri.toString()))
                    .addOnFailureListener(e -> doAdd(etMake, etModel, etYear, etColor, etPlate, spnType, finalVc, ""));
            } else {
                doAdd(etMake, etModel, etYear, etColor, etPlate, spnType, vc, "");
            }
        });

        lvCars.setOnItemLongClickListener((p, v, pos, id) -> {
            if (pos < carIds.size()) {
                FirestoreHelper.deleteVehicle(carIds.get(pos))
                    .addOnSuccessListener(x -> { Toast.makeText(this, "Removed", Toast.LENGTH_SHORT).show(); loadCars(); });
            }
            return true;
        });
    }

    private void doAdd(EditText make, EditText model, EditText year, EditText color,
                       EditText plate, Spinner type, String vc, String photoUrl) {
        FirestoreHelper.addVehicle(user.getUid(),
                make.getText().toString(), model.getText().toString(),
                color.getText().toString(), plate.getText().toString(),
                year.getText().toString(), type.getSelectedItem().toString(),
                vc, photoUrl)
            .addOnSuccessListener(ref -> { Toast.makeText(this, "Vehicle added!", Toast.LENGTH_SHORT).show(); loadCars(); });
    }

    private void loadCars() {
        carsList.clear(); carIds.clear();
        FirestoreHelper.getVehicles(user.getUid()).addOnSuccessListener(snap -> {
            for (DocumentSnapshot d : snap.getDocuments()) {
                carsList.add(d.getString("make") + " " + d.getString("model") +
                        " [" + d.getString("numberplate") + "] · " + d.getString("vehicleClass"));
                carIds.add(d.getId());
            }
            if (carsList.isEmpty()) carsList.add("No vehicles yet. Long-press to remove.");
            adapter.notifyDataSetChanged();
        });
    }
}

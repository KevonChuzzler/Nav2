package com.navipark.app;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;

public class ParkActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_park);

        ListView lvLocations = findViewById(R.id.lvLocations);

        ArrayList<String> locations = new ArrayList<>();
        locations.add("UMP");
        locations.add("Ilanga Mall");
        locations.add("Riverside Mall");
        locations.add("Mbombela Stadium");
        locations.add("The Capital Inn  🛎 (Valet)");
        locations.add("Protea Hotel  🛎 (Valet)");
        locations.add("Lin Acres");

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, locations);
        lvLocations.setAdapter(adapter);

        lvLocations.setOnItemClickListener((parent, view, position, id) -> {
            String raw = locations.get(position).split("  ")[0].trim();
            Intent i = new Intent(ParkActivity.this, SpotSelectionActivity.class);
            i.putExtra("selected_location", raw);
            startActivity(i);
        });
    }
}

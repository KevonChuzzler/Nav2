package com.navipark.app;

import android.os.Bundle;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.appcompat.app.AppCompatActivity;

public class NavigationActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_navigation);

        WebView mapView = findViewById(R.id.webViewMap);
        WebSettings s = mapView.getSettings();
        s.setJavaScriptEnabled(true);
        mapView.setWebViewClient(new WebViewClient());

        // Centred on Mbombela / Nelspruit with all 7 locations
        String html = "<!DOCTYPE html><html><head><style>body{margin:0;padding:0}</style></head><body>" +
                "<iframe width='100%' height='100%' style='border:0;position:absolute;top:0;left:0'" +
                " loading='lazy' allowfullscreen" +
                " src='https://maps.google.com/maps?q=Mbombela,Mpumalanga&output=embed'>" +
                "</iframe></body></html>";
        mapView.loadData(html, "text/html", "UTF-8");
    }
}

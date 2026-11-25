package com.example.fishertech;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

import com.google.android.material.button.MaterialButton;

public class HelpSupportActivity extends AppCompatActivity {

    private static final String SUPPORT_EMAIL = "johnbernard.manantan@cvsu.edu.ph";
    private static final String EMERGENCY_HOTLINE = "09508611569";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_help_support);

        ImageButton btnBack = findViewById(R.id.btnBack);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        // Tiyaking ang back gesture/button ay bumabalik nang maayos sa pinanggalingang Settings screen
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finish();
            }
        });

        MaterialButton btnEmailSupport = findViewById(R.id.btnEmailSupport);
        MaterialButton btnCopyHotline = findViewById(R.id.btnCopyHotline);
        MaterialButton btnCallEmergency = findViewById(R.id.btnCallEmergency);

        if (btnEmailSupport != null) {
            btnEmailSupport.setOnClickListener(v -> openSupportEmail());
        }

        if (btnCopyHotline != null) {
            btnCopyHotline.setOnClickListener(v -> copyHotlineToClipboard());
        }

        if (btnCallEmergency != null) {
            btnCallEmergency.setOnClickListener(v -> openDialer());
        }
    }

    private void openSupportEmail() {
        Intent intent = new Intent(Intent.ACTION_SENDTO);
        intent.setData(Uri.parse("mailto:" + SUPPORT_EMAIL));
        intent.putExtra(Intent.EXTRA_SUBJECT, "FisherTech Support Request");
        try {
            startActivity(Intent.createChooser(intent, "Pumili ng Email App"));
        } catch (Exception e) {
            Toast.makeText(this, "Walang naka-install na email app.", Toast.LENGTH_SHORT).show();
        }
    }

    private void copyHotlineToClipboard() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            ClipData clip = ClipData.newPlainText("Emergency Hotline", EMERGENCY_HOTLINE);
            clipboard.setPrimaryClip(clip);
            Toast.makeText(this, "Nakopya ang hotline: " + EMERGENCY_HOTLINE, Toast.LENGTH_SHORT).show();
        }
    }

    private void openDialer() {
        Intent intent = new Intent(Intent.ACTION_DIAL);
        intent.setData(Uri.parse("tel:" + EMERGENCY_HOTLINE));
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Hindi mabuksan ang phone dialer.", Toast.LENGTH_SHORT).show();
        }
    }
}
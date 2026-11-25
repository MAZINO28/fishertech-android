package com.example.fishertech;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.Toolbar;

import com.google.android.material.switchmaterial.SwitchMaterial;

public class SettingsActivity extends AppCompatActivity {

    Toolbar toolbar;

    SwitchMaterial switchWeather;

    TextView btnChangePassword;
    TextView btnHelp;
    TextView btnPrivacy;
    TextView btnAbout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        // TOOLBAR
        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(false);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        // INITIALIZE VIEWS
        switchWeather = findViewById(R.id.switchWeather);
        btnChangePassword = findViewById(R.id.btnChangePassword);
        btnHelp = findViewById(R.id.btnHelp);
        btnPrivacy = findViewById(R.id.btnPrivacy);
        btnAbout = findViewById(R.id.btnAbout);

        // WEATHER ALERT SWITCH
        switchWeather.setOnCheckedChangeListener((buttonView, isChecked) -> {
            String status = isChecked ? "ON" : "OFF";
            Toast.makeText(this, "Weather Alerts: " + status, Toast.LENGTH_SHORT).show();
        });

        // CHANGE PASSWORD
        btnChangePassword.setOnClickListener(v -> {
            Intent intent = new Intent(SettingsActivity.this, ChangePasswordActivity.class);
            startActivity(intent);
        });

        // HELP AND SUPPORT
        btnHelp.setOnClickListener(v -> {
            Intent intent = new Intent(SettingsActivity.this, HelpSupportActivity.class);
            startActivity(intent);
        });

        // PRIVACY POLICY
        btnPrivacy.setOnClickListener(v -> {
            Intent intent = new Intent(SettingsActivity.this, PrivacyPolicyActivity.class);
            startActivity(intent);
        });

        // ABOUT
        btnAbout.setOnClickListener(v -> {
            Intent intent = new Intent(SettingsActivity.this, AboutActivity.class);
            startActivity(intent);
        });
    }

    // BACK BUTTON
    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
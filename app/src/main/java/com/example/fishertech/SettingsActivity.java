package com.example.fishertech;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.google.android.material.switchmaterial.SwitchMaterial;

public class SettingsActivity extends AppCompatActivity {

    public static final String PREFS_NAME = "FisherTechPrefs";
    public static final String KEY_WEATHER_ALERTS = "weather_alerts_enabled";

    Toolbar toolbar;
    SwitchMaterial switchWeather, switchDarkMode;

    TextView btnChangePassword;
    TextView btnHelp;
    TextView btnPrivacy;
    TextView btnAbout;

    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppTheme.applySavedTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        // TOOLBAR
        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(false);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        // INITIALIZE VIEWS
        switchWeather = findViewById(R.id.switchWeather);
        switchDarkMode = findViewById(R.id.switchDarkMode);
        btnChangePassword = findViewById(R.id.btnChangePassword);
        btnHelp = findViewById(R.id.btnHelp);
        btnPrivacy = findViewById(R.id.btnPrivacy);
        btnAbout = findViewById(R.id.btnAbout);

        // I-load ang naka-save na state (default: true / ON)
        boolean isWeatherAlertOn = prefs.getBoolean(KEY_WEATHER_ALERTS, true);
        switchWeather.setChecked(isWeatherAlertOn);

        // WEATHER ALERT SWITCH
        switchWeather.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean(KEY_WEATHER_ALERTS, isChecked).apply();
            String status = isChecked ? "ON" : "OFF";
            Toast.makeText(this, "Babala sa Panahon: " + status, Toast.LENGTH_SHORT).show();
        });

        switchDarkMode.setChecked(AppTheme.isDarkModeEnabled(prefs));
        switchDarkMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            AppTheme.saveDarkMode(prefs, isChecked);
            AppTheme.setDarkMode(isChecked);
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
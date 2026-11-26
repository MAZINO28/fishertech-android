package com.example.fishertech;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class AdminProfileActivity extends AppCompatActivity {

    private Button btnEditProfile, btnLogout;
    private ImageView btnBack, ivProfilePic;
    private LinearLayout btnSettings;
    private TextView tvProfileName, tvProfileEmail, tvProfilePhone, tvProfileLocation, tvHeaderName;
    private FirebaseAuth mAuth;
    private DatabaseReference mDatabase;
    private DatabaseReference userProfileRef;
    private ValueEventListener profileListener;
    private boolean isLoggingOut = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_profile);

        mAuth = FirebaseAuth.getInstance();
        mDatabase = FirebaseDatabase.getInstance().getReference();

        initViews();
        loadUserProfile();
        setupClickListeners();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        removeProfileListener();
    }

    private void removeProfileListener() {
        if (userProfileRef != null && profileListener != null) {
            userProfileRef.removeEventListener(profileListener);
        }
        profileListener = null;
    }

    private void initViews() {
        if (findViewById(R.id.main) != null) {
            ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
                return insets;
            });
        }
        btnEditProfile = findViewById(R.id.btnEditProfile);
        btnLogout = findViewById(R.id.btnLogout);
        btnBack = findViewById(R.id.btnBack);
        btnSettings = findViewById(R.id.btnSettings);
        ivProfilePic = findViewById(R.id.iv_profile_pic);
        tvHeaderName = findViewById(R.id.tvHeaderName);
        tvProfileName = findViewById(R.id.tvProfileName);
        tvProfileEmail = findViewById(R.id.tvProfileEmail);
        tvProfilePhone = findViewById(R.id.tvProfilePhone);
        tvProfileLocation = findViewById(R.id.tvProfileLocation);
    }

    private void loadUserProfile() {
        if (mAuth.getCurrentUser() == null) return;

        String userId = mAuth.getCurrentUser().getUid();
        userProfileRef = mDatabase.child("FisherTech").child("Users").child(userId);
        profileListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (isLoggingOut || mAuth.getCurrentUser() == null) return;

                if (snapshot.exists()) {
                    String name = snapshot.child("name").getValue(String.class);
                    String email = snapshot.child("email").getValue(String.class);
                    String phone = snapshot.child("phone").getValue(String.class);
                    String location = snapshot.child("location").getValue(String.class);
                    String imageUrl = snapshot.child("profile_pic").getValue(String.class);

                    tvHeaderName.setText(name != null ? name : "Admin");
                    tvProfileName.setText(name != null ? name : "--");
                    tvProfileEmail.setText(email != null ? email : "--");
                    tvProfilePhone.setText(phone != null ? phone : "--");
                    tvProfileLocation.setText(location != null ? location : "--");

                    if (imageUrl != null && !imageUrl.isEmpty()) {
                        Glide.with(AdminProfileActivity.this)
                                .load(imageUrl)
                                .placeholder(R.drawable.ic_user_placeholder)
                                .error(R.drawable.ic_user_placeholder)
                                .into(ivProfilePic);
                    } else {
                        ivProfilePic.setImageResource(R.drawable.ic_user_placeholder);
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (isLoggingOut || mAuth.getCurrentUser() == null) return;
                Log.w("AdminProfileActivity", "Database error: " + error.getMessage());
            }
        };
        userProfileRef.addValueEventListener(profileListener);
    }

    private void setupClickListeners() {
        btnBack.setOnClickListener(v -> {
            Intent intent = new Intent(AdminProfileActivity.this, DashboardAdminActivity.class);
            startActivity(intent);
            overridePendingTransition(0, 0);
            finish();
        });

        btnEditProfile.setOnClickListener(v -> {
            Intent intent = new Intent(AdminProfileActivity.this, AdminEditProfileActivity.class);
            startActivity(intent);
        });

        btnSettings.setOnClickListener(v -> {
            Intent intent = new Intent(AdminProfileActivity.this, AdminSettingsActivity.class);
            startActivity(intent);
        });

        btnLogout.setOnClickListener(v -> {
            isLoggingOut = true;
            removeProfileListener();
            mAuth.signOut();
            Intent intent = new Intent(AdminProfileActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }
}
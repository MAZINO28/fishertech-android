package com.example.fishertech;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide; // IMPORTANTE: Glide library
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminEditProfileActivity extends AppCompatActivity {

    private EditText etName, etEmail, etPhone, etLocation;
    private Button btnSave, btnChangePhoto;
    private ImageView btnBack, ivProfilePic;

    private FirebaseAuth mAuth;
    private DatabaseReference mDatabase;
    private Uri imageUri;

    // Supabase Secret Key para sa Profiles Storage Bucket Upload
    private final String secretKey = "sb_secret_eMtJB80qGyRT5O3_v-vMPw_dGqJH9kk";

    private final ActivityResultLauncher<Intent> galleryLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    imageUri = result.getData().getData();
                    ivProfilePic.setImageURI(imageUri);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_edit_profile);

        mAuth = FirebaseAuth.getInstance();
        mDatabase = FirebaseDatabase.getInstance().getReference();

        initViews();
        loadUserData();
        setupClickListeners();
    }

    private void initViews() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        etName = findViewById(R.id.et_name);
        etEmail = findViewById(R.id.et_email);
        etPhone = findViewById(R.id.et_phone);
        etLocation = findViewById(R.id.et_location);
        btnSave = findViewById(R.id.btnSave);
        btnBack = findViewById(R.id.btnBack);
        ivProfilePic = findViewById(R.id.iv_edit_profile_pic);
        btnChangePhoto = findViewById(R.id.btnChangePhoto);
    }

    private void loadUserData() {
        String userId = mAuth.getCurrentUser().getUid();
        mDatabase.child("FisherTech").child("Users").child(userId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    etName.setText(snapshot.child("name").getValue(String.class));
                    etEmail.setText(snapshot.child("email").getValue(String.class));
                    etPhone.setText(snapshot.child("phone").getValue(String.class));
                    etLocation.setText(snapshot.child("location").getValue(String.class));

                    // DITO ANG PAG-LOAD NG IMAGE GAMIT ANG GLIDE
                    String imageUrl = snapshot.child("profile_pic").getValue(String.class);
                    if (imageUrl != null && !imageUrl.isEmpty()) {
                        Glide.with(AdminEditProfileActivity.this)
                                .load(imageUrl)
                                .placeholder(R.drawable.ic_user_placeholder)
                                .error(R.drawable.ic_user_placeholder)
                                .into(ivProfilePic);
                    }
                }
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(AdminEditProfileActivity.this, "Error loading data", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupClickListeners() {
        ivProfilePic.setOnClickListener(v -> openGallery());
        btnChangePhoto.setOnClickListener(v -> openGallery());
        btnBack.setOnClickListener(v -> finish());
        btnSave.setOnClickListener(v -> updateProfile());
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setType("image/*");
        galleryLauncher.launch(intent);
    }

    private void updateProfile() {
        String name = etName.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        String location = etLocation.getText().toString().trim();

        if (name.isEmpty()) {
            Toast.makeText(this, "Pangalan ay kailangan.", Toast.LENGTH_SHORT).show();
            return;
        }

        String userId = mAuth.getCurrentUser().getUid();

        if (imageUri != null) {
            String mimeType = getContentResolver().getType(imageUri);
            if (mimeType == null) {
                mimeType = "image/jpeg";
            }
            String fileExtension = ".jpg";
            if (mimeType.contains("png")) {
                fileExtension = ".png";
            } else if (mimeType.contains("webp")) {
                fileExtension = ".webp";
            }

            final String finalMimeType = mimeType;
            String fileName = userId + fileExtension;

            // Tamang Supabase REST API upload endpoint at Public URL
            String supabaseUploadUrl = "https://kwjlpljmxffittpkhbyz.supabase.co/storage/v1/object/profiles/" + fileName;
            String publicImageUrl = "https://kwjlpljmxffittpkhbyz.supabase.co/storage/v1/object/public/profiles/" + fileName;

            Toast.makeText(this, "Nag-a-upload ng profile pic sa Supabase...", Toast.LENGTH_SHORT).show();

            ExecutorService executor = Executors.newSingleThreadExecutor();
            executor.execute(() -> {
                try {
                    InputStream inputStream = getContentResolver().openInputStream(imageUri);
                    byte[] imageBytes = readBytes(inputStream);
                    if (inputStream != null) inputStream.close();

                    URL url = new URL(supabaseUploadUrl);
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("POST");
                    conn.setRequestProperty("apikey", secretKey);
                    conn.setRequestProperty("Authorization", "Bearer " + secretKey);
                    conn.setRequestProperty("Content-Type", finalMimeType);
                    conn.setRequestProperty("x-upsert", "true");
                    conn.setDoOutput(true);

                    OutputStream os = conn.getOutputStream();
                    os.write(imageBytes);
                    os.flush();
                    os.close();

                    int responseCode = conn.getResponseCode();

                    if (responseCode == HttpURLConnection.HTTP_OK || responseCode == HttpURLConnection.HTTP_CREATED) {
                        runOnUiThread(() -> saveToDatabase(userId, name, phone, location, publicImageUrl));
                    } else {
                        BufferedReader br = new BufferedReader(new InputStreamReader(conn.getErrorStream()));
                        StringBuilder sb = new StringBuilder();
                        String line;
                        while ((line = br.readLine()) != null) {
                            sb.append(line);
                        }
                        String errorDetails = sb.toString();
                        runOnUiThread(() -> Toast.makeText(this, "Supabase Error " + responseCode + ": " + errorDetails, Toast.LENGTH_LONG).show());
                    }
                    conn.disconnect();
                } catch (Exception e) {
                    e.printStackTrace();
                    runOnUiThread(() -> Toast.makeText(this, "Exception: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
            });
        } else {
            saveToDatabase(userId, name, phone, location, null);
        }
    }

    private byte[] readBytes(InputStream inputStream) throws java.io.IOException {
        ByteArrayOutputStream byteBuffer = new ByteArrayOutputStream();
        int bufferSize = 1024;
        byte[] buffer = new byte[bufferSize];
        int len;
        while ((len = inputStream.read(buffer)) != -1) {
            byteBuffer.write(buffer, 0, len);
        }
        return byteBuffer.toByteArray();
    }

    private void saveToDatabase(String userId, String name, String phone, String location, String imageUrl) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("name", name);
        updates.put("phone", phone);
        updates.put("location", location);
        if (imageUrl != null) updates.put("profile_pic", imageUrl);

        mDatabase.child("FisherTech").child("Users").child(userId).updateChildren(updates)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Admin profile updated successfully!", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Update failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }
}
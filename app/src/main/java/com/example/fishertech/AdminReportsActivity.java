package com.example.fishertech;

import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AdminReportsActivity extends AppCompatActivity {

    private RadioGroup radioGroupCategory;
    private EditText etDescription, etAdditionalRemarks;
    private Button btnSubmitReport;
    private Button btnAttachReportImage, btnClearReportImage;
    private ImageView ivReportImagePreview;
    private RecyclerView rvReportFeed;
    private BottomNavigationView bottomNav;
    private ImageView notification;
    private SwipeRefreshLayout swipeRefreshLayout;

    private List<ReportPost> postList = new ArrayList<>();
    private AdminReportAdapter reportAdapter;
    private DatabaseReference dbRef;
    private FirebaseAuth mAuth;
    private Uri selectedReportImageUri;
    private ActivityResultLauncher<String> imagePickerLauncher;
    private String pendingReportScrollId;

    // ✅ Para sa Real-time Notification Badge Listener
    private DatabaseReference notifRef;
    private ValueEventListener badgeListener;
    private BottomNavigationBadgeListener bottomNavigationBadgeListener;
    private ValueEventListener reportsListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppTheme.applySavedMode(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_reports);

        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(), uri -> {
                    if (uri == null) return;
                    selectedReportImageUri = uri;
                    Glide.with(AdminReportsActivity.this).load(uri).centerCrop().into(ivReportImagePreview);
                    ivReportImagePreview.setVisibility(View.VISIBLE);
                    btnClearReportImage.setVisibility(View.VISIBLE);
                });

        mAuth = FirebaseAuth.getInstance();
        dbRef = FirebaseDatabase.getInstance().getReference();
        notifRef = FirebaseDatabase.getInstance().getReference().child("FisherTech").child("notifications");

        radioGroupCategory = findViewById(R.id.radioGroupCategory);
        etDescription = findViewById(R.id.etDescription);
        etAdditionalRemarks = findViewById(R.id.etAdditionalRemarks);
        btnSubmitReport = findViewById(R.id.btnSubmitReport);
        btnAttachReportImage = findViewById(R.id.btnAttachReportImage);
        btnClearReportImage = findViewById(R.id.btnClearReportImage);
        ivReportImagePreview = findViewById(R.id.ivReportImagePreview);
        rvReportFeed = findViewById(R.id.rvReportFeed);
        bottomNav = findViewById(R.id.bottomNav);
        notification = findViewById(R.id.notification);
        swipeRefreshLayout = findViewById(R.id.swipeRefreshLayout);
        if (swipeRefreshLayout != null) {
            swipeRefreshLayout.setOnChildScrollUpCallback((parent, child) -> {
                View scrollView = findViewById(R.id.adminReportsScrollView);
                return scrollView != null && scrollView.canScrollVertically(-1);
            });
        }

        if (notification != null) {
            notification.setOnClickListener(v -> {
                Intent intent = new Intent(AdminReportsActivity.this, NotificationActivity.class);
                startActivity(intent);
            });
        }

        rvReportFeed.setLayoutManager(new LinearLayoutManager(this));

        reportAdapter = new AdminReportAdapter(postList, new AdminReportAdapter.OnActionClickListener() {
            @Override
            public void onSaveClick(ReportPost post) {
                saveReportAsTxtFile(post);
            }

            @Override
            public void onDeleteClick(ReportPost post) {
                deleteReportFromFirebase(post);
            }
        });
        rvReportFeed.setAdapter(reportAdapter);

        // ✅ Swipe-to-Refresh Listener
        if (swipeRefreshLayout != null) {
            swipeRefreshLayout.setOnRefreshListener(this::loadReportsFromFirebase);
        }

        btnSubmitReport.setOnClickListener(v -> submitReportToFirebase());
        btnAttachReportImage.setOnClickListener(v -> imagePickerLauncher.launch("image/*"));
        btnClearReportImage.setOnClickListener(v -> clearSelectedReportImage());
        setupNavigation();
        bottomNavigationBadgeListener = new BottomNavigationBadgeListener(this, bottomNav);
    }

    // ✅ Simulan ang badge listener tuwing nakikita ang screen
    @Override
    protected void onStart() {
        super.onStart();
        startBadgeListener();
        bottomNavigationBadgeListener.start();
        startReportsListener();
    }

    // ✅ Itigil ang listener kapag lumipat ng ibang screen para walang memory leak
    @Override
    protected void onStop() {
        super.onStop();
        stopBadgeListener();
        bottomNavigationBadgeListener.stop();
        stopReportsListener();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Notificationprefs.setLastSeenUlat(this, System.currentTimeMillis());
        bottomNavigationBadgeListener.clearBadge(R.id.nav_report);
    }

    // ================== UNREAD BADGE SYSTEM ==================

    private void startBadgeListener() {
        if (badgeListener != null) return;

        badgeListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                long lastSeen = Notificationprefs.getLastSeen(AdminReportsActivity.this);

                int unreadCount = 0;
                for (DataSnapshot snap : snapshot.getChildren()) {
                    Long createdAt = snap.child("created_at").getValue(Long.class);
                    if (createdAt == null) continue;

                    if (createdAt <= lastSeen) continue;
                    unreadCount++;
                }

                updateBadge(unreadCount);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e("BadgeError", "Error loading unread notifications: " + error.getMessage());
            }
        };

        notifRef.addValueEventListener(badgeListener);
    }

    private void stopBadgeListener() {
        if (badgeListener != null && notifRef != null) {
            notifRef.removeEventListener(badgeListener);
        }
        badgeListener = null;
    }

    private void updateBadge(int unreadCount) {
        View toolbarView = findViewById(R.id.toolbar);
        if (toolbarView == null) return;

        TextView tvBadge = toolbarView.findViewById(R.id.tvNotificationBadge);
        if (tvBadge == null) return;

        if (unreadCount > 0) {
            tvBadge.setVisibility(View.VISIBLE);
            tvBadge.setText(unreadCount > 99 ? "99+" : String.valueOf(unreadCount));
            tvBadge.bringToFront();
        } else {
            tvBadge.setVisibility(View.GONE);
        }
    }

    // ========================================================

    private void saveReportAsTxtFile(ReportPost post) {
        String fileName = "FisherTech_AdminReport_" + System.currentTimeMillis() + ".txt";
        String fileContent = "=== FISHERTECH ADMIN REPORT ===\n" +
                "Nag-ulat / Admin: " + post.name + "\n" +
                "Kategorya: " + post.category + "\n" +
                "Oras/Petsa: " + post.timestamp + "\n\n" +
                "Deskripsyon:\n" + post.description + "\n\n" +
                "Karagdagang Puna:\n" + (post.additionalRemarks != null && !post.additionalRemarks.isEmpty() ? post.additionalRemarks : "Wala") + "\n" +
                "===============================";

        boolean isSaved = false;

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                values.put(MediaStore.Downloads.MIME_TYPE, "text/plain");
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);

                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri != null) {
                    try (OutputStream outputStream = getContentResolver().openOutputStream(uri)) {
                        if (outputStream != null) {
                            outputStream.write(fileContent.getBytes());
                            isSaved = true;
                        }
                    }
                }
            } else {
                java.io.File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                if (!downloadsDir.exists()) {
                    downloadsDir.mkdirs();
                }
                java.io.File file = new java.io.File(downloadsDir, fileName);
                try (java.io.FileOutputStream fos = new java.io.FileOutputStream(file)) {
                    fos.write(fileContent.getBytes());
                    isSaved = true;
                }
            }

            if (isSaved) {
                Toast.makeText(this, "Tagumpay na nai-save ang ulat sa Downloads folder!", Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "Hindi nai-save ang ulat.", Toast.LENGTH_SHORT).show();
            }

        } catch (Exception e) {
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void deleteReportFromFirebase(ReportPost post) {
        if (post == null) return;
        String reportId = post.getReportId();
        if (reportId != null) {
            dbRef.child("reports").child(reportId).removeValue()
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(this, "Tagumpay na na-delete ang ulat.", Toast.LENGTH_SHORT).show();
                        String imageUrl = post.getImageUrl();
                        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
                            ReportImageUploader.deleteByPublicUrl(imageUrl,
                                    new ReportImageUploader.DeleteCallback() {
                                        @Override
                                        public void onSuccess() {
                                            Log.d("AdminReportsActivity",
                                                    "Report image deleted or already absent.");
                                        }

                                        @Override
                                        public void onFailure(int statusCode, String message) {
                                            Log.e("AdminReportsActivity",
                                                    "Report image deletion failed (" + statusCode + "): " + message);
                                            Toast.makeText(AdminReportsActivity.this,
                                                    "Ulat was deleted, but its image could not be removed: "
                                                            + message,
                                                    Toast.LENGTH_LONG).show();
                                        }
                                    });
                        }
                    })
                    .addOnFailureListener(e -> Toast.makeText(this,
                            "Hindi na-delete ang ulat: " + e.getMessage(), Toast.LENGTH_LONG).show());
        }
    }

    private void loadReportsFromFirebase() {
        dbRef.child("reports").addListenerForSingleValueEvent(createReportsListener());
    }

    private void startReportsListener() {
        if (reportsListener == null) {
            reportsListener = createReportsListener();
            dbRef.child("reports").addValueEventListener(reportsListener);
        }
    }

    private void stopReportsListener() {
        if (reportsListener != null) {
            dbRef.child("reports").removeEventListener(reportsListener);
            reportsListener = null;
        }
    }

    private ValueEventListener createReportsListener() {
        return new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                postList.clear();

                if (!snapshot.exists()) {
                    reportAdapter.notifyDataSetChanged();
                    if (swipeRefreshLayout != null) swipeRefreshLayout.setRefreshing(false);
                    return;
                }

                List<ReportPost> loadedPosts = new ArrayList<>();
                long totalChildren = snapshot.getChildrenCount();
                final int[] processedCount = {0};

                for (DataSnapshot data : snapshot.getChildren()) {
                    String reportId = data.getKey();
                    String category = data.child("type").getValue(String.class);
                    String desc = data.child("description").getValue(String.class);
                    String remarks = data.child("additional_remarks").getValue(String.class);
                    String imageUrl = data.child("imageUrl").getValue(String.class);
                    String uid = data.child("uid").getValue(String.class);
                    Long createdAtObj = data.child("created_at").getValue(Long.class);
                    final long createdAt = (createdAtObj != null) ? createdAtObj : 0L;

                    String timeString = "Kamakailan lang";
                    if (createdAt > 0L) {
                        long currentTime = System.currentTimeMillis();
                        long timeDifference = currentTime - createdAt;
                        long oneDayMillis = 24L * 60L * 60L * 1000L;

                        Calendar postDate = Calendar.getInstance();
                        postDate.setTimeInMillis(createdAt);

                        Calendar currentDate = Calendar.getInstance();
                        currentDate.setTimeInMillis(currentTime);

                        boolean isSameDay = postDate.get(Calendar.YEAR) == currentDate.get(Calendar.YEAR) &&
                                postDate.get(Calendar.DAY_OF_YEAR) == currentDate.get(Calendar.DAY_OF_YEAR);

                        if (isSameDay) {
                            SimpleDateFormat timeFormat = new SimpleDateFormat("h:mm a", Locale.getDefault());
                            timeString = timeFormat.format(new Date(createdAt));
                        } else if (timeDifference < (7 * oneDayMillis)) {
                            SimpleDateFormat dayFormat = new SimpleDateFormat("EEE, h:mm a", Locale.getDefault());
                            timeString = dayFormat.format(new Date(createdAt));
                        } else {
                            SimpleDateFormat fullFormat = new SimpleDateFormat("MMM d, h:mm a", Locale.getDefault());
                            timeString = fullFormat.format(new Date(createdAt));
                        }
                    }

                    final String finalTime = timeString;

                    if (uid != null) {
                        dbRef.child("FisherTech")
                                .child("Users")
                                .child(uid)
                                .addListenerForSingleValueEvent(new ValueEventListener() {
                                    @Override
                                    public void onDataChange(@NonNull DataSnapshot userSnapshot) {
                                        String name = userSnapshot.child("name").getValue(String.class);
                                        if (name == null) name = "ADMIN";
                                        String profileImageUrl = userSnapshot.child("profile_pic").getValue(String.class);
                                        ReportPost post = new ReportPost(reportId, name, category, desc, remarks,
                                                finalTime, profileImageUrl, createdAt);
                                        post.imageUrl = imageUrl;
                                        loadedPosts.add(post);

                                        processedCount[0]++;
                                        if (processedCount[0] == totalChildren) {
                                            finishLoadingReports(loadedPosts);
                                        }
                                    }

                                    @Override
                                    public void onCancelled(@NonNull DatabaseError error) {
                                        ReportPost post = new ReportPost(reportId, "ADMIN", category, desc,
                                                remarks, finalTime, null, createdAt);
                                        post.imageUrl = imageUrl;
                                        loadedPosts.add(post);
                                        processedCount[0]++;
                                        if (processedCount[0] == totalChildren) {
                                            finishLoadingReports(loadedPosts);
                                        }
                                    }
                                });
                    } else {
                        ReportPost post = new ReportPost(reportId, "ADMIN", category, desc, remarks,
                                finalTime, null, createdAt);
                        post.imageUrl = imageUrl;
                        loadedPosts.add(post);
                        processedCount[0]++;
                        if (processedCount[0] == totalChildren) {
                            finishLoadingReports(loadedPosts);
                        }
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(AdminReportsActivity.this, "Error: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                if (swipeRefreshLayout != null) swipeRefreshLayout.setRefreshing(false);
            }
        };
    }

    private void finishLoadingReports(List<ReportPost> loadedPosts) {
        // Pinakabagong ulat sa taas (descending ayon sa createdAt)
        Collections.sort(loadedPosts, (a, b) -> Long.compare(b.createdAt, a.createdAt));
        postList.clear();
        postList.addAll(loadedPosts);
        reportAdapter.notifyDataSetChanged();
        if (pendingReportScrollId != null) {
            for (int i = 0; i < postList.size(); i++) {
                if (pendingReportScrollId.equals(postList.get(i).reportId)) {
                    rvReportFeed.scrollToPosition(i);
                    pendingReportScrollId = null;
                    break;
                }
            }
        }
        if (swipeRefreshLayout != null) swipeRefreshLayout.setRefreshing(false);
    }

    private void submitReportToFirebase() {
        String desc = etDescription.getText().toString().trim();
        String remarks = etAdditionalRemarks.getText().toString().trim();
        int selectedId = radioGroupCategory.getCheckedRadioButtonId();

        if (selectedId == -1) {
            Toast.makeText(this, "Pumili ng kategorya ng ulat", Toast.LENGTH_SHORT).show();
            return;
        }

        RadioButton selectedRadioButton = findViewById(selectedId);
        String cat = selectedRadioButton.getText().toString();

        FirebaseUser user = mAuth.getCurrentUser();

        if (desc.isEmpty()) {
            Toast.makeText(this, "Punan ang description", Toast.LENGTH_SHORT).show();
            return;
        }

        if (user == null) {
            Toast.makeText(this, "Mag-login muna upang magpadala ng ulat.", Toast.LENGTH_SHORT).show();
            return;
        }
        long now = System.currentTimeMillis();
        btnSubmitReport.setEnabled(false);
        if (selectedReportImageUri == null) {
            saveReportToDatabase(user, cat, desc, remarks, now, null);
            return;
        }

        Toast.makeText(this, "Ina-upload ang larawan...", Toast.LENGTH_SHORT).show();
        ReportImageUploader.upload(getContentResolver(), selectedReportImageUri, "admin",
                user.getUid(), now, new ReportImageUploader.Callback() {
                    @Override
                    public void onSuccess(String publicUrl) {
                        saveReportToDatabase(user, cat, desc, remarks, now, publicUrl);
                    }

                    @Override
                    public void onFailure(String message) {
                        btnSubmitReport.setEnabled(true);
                        Toast.makeText(AdminReportsActivity.this,
                                "Hindi na-upload ang larawan: " + message, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void saveReportToDatabase(FirebaseUser user, String category, String description,
                                     String remarks, long createdAt, String imageUrl) {
        String reportId = dbRef.child("reports").push().getKey();
        if (reportId == null) {
            btnSubmitReport.setEnabled(true);
            Toast.makeText(this, "Hindi makagawa ng report entry.", Toast.LENGTH_SHORT).show();
            return;
        }
        Map<String, Object> reportData = new HashMap<>();
        reportData.put("uid", user.getUid());
        reportData.put("type", category);
        reportData.put("description", description);
        reportData.put("additional_remarks", remarks);
        reportData.put("status", "received");
        reportData.put("created_at", createdAt);
        if (imageUrl != null) reportData.put("imageUrl", imageUrl);

        dbRef.child("reports").child(reportId).setValue(reportData).addOnCompleteListener(task -> {
            btnSubmitReport.setEnabled(true);
            if (task.isSuccessful()) {
                pendingReportScrollId = reportId;
                createAdminReportNotification(reportId, user.getUid(), category, description, createdAt);
                etDescription.setText("");
                etAdditionalRemarks.setText("");
                radioGroupCategory.clearCheck();
                clearSelectedReportImage();
                Toast.makeText(this, "Ulat naipadala na!", Toast.LENGTH_SHORT).show();
                loadReportsFromFirebase();
            } else {
                String message = task.getException() != null
                        ? task.getException().getMessage() : "Hindi na-save ang ulat.";
                Toast.makeText(this, "Hindi naipadala ang ulat: " + message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void clearSelectedReportImage() {
        selectedReportImageUri = null;
        Glide.with(this).clear(ivReportImagePreview);
        ivReportImagePreview.setVisibility(View.GONE);
        btnClearReportImage.setVisibility(View.GONE);
    }

    // ✅ Helper method para gumawa ng notification mula sa admin reports side
    private void createAdminReportNotification(String reportId, String uid, String category,
                                               String description, long createdAt) {
        dbRef.child("FisherTech").child("Users").child(uid)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot userSnap) {
                        String name = userSnap.child("name").getValue(String.class);
                        if (name == null) name = "Admin";
                        String profileUrl = userSnap.child("profile_pic").getValue(String.class);

                        Map<String, Object> map = new HashMap<>();
                        map.put("title", name + " - " + category);
                        map.put("message", description);
                        map.put("created_at", createdAt);
                        map.put("type", "community_report");
                        map.put("target", "all");
                        map.put("uid", uid);
                        if (profileUrl != null && !profileUrl.trim().isEmpty()) {
                            map.put("senderProfileUrl", profileUrl);
                        }

                        dbRef.child("FisherTech").child("notifications")
                                .child("report_" + reportId).setValue(map);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void setupNavigation() {
        if (bottomNav != null) {
            bottomNav.setSelectedItemId(R.id.nav_report);
            bottomNav.setOnItemSelectedListener(item -> {
                int id = item.getItemId();
                if (id == R.id.nav_report) {
                    return true;
                }

                Intent intent = null;
                if (id == R.id.nav_home) {
                    intent = new Intent(this, DashboardAdminActivity.class);
                } else if (id == R.id.nav_location) {
                    intent = new Intent(this, AdminLocationActivity.class);
                } else if (id == R.id.nav_chat) {
                    intent = new Intent(this, AdminChatActivity.class);
                } else if (id == R.id.nav_profile) {
                    intent = new Intent(this, AdminProfileActivity.class);
                }

                if (intent != null) {
                    startActivity(intent);
                    overridePendingTransition(0, 0);
                    finish();
                    return true;
                }
                return false;
            });
        }
    }

    public static class ReportPost {
        public String reportId;
        public String name;
        public String category;
        public String description;
        public String additionalRemarks;
        public String timestamp;
        public String profileImageUrl;
        public String imageUrl;
        public long createdAt;

        public ReportPost() {
        }

        public ReportPost(String reportId, String name, String category, String description, String additionalRemarks, String timestamp) {
            this(reportId, name, category, description, additionalRemarks, timestamp, null, 0L);
        }

        public ReportPost(String reportId, String name, String category, String description, String additionalRemarks,
                          String timestamp, String profileImageUrl) {
            this(reportId, name, category, description, additionalRemarks, timestamp, profileImageUrl, 0L);
        }

        public ReportPost(String reportId, String name, String category, String description, String additionalRemarks,
                          String timestamp, String profileImageUrl, long createdAt) {
            this.reportId = reportId;
            this.name = name;
            this.category = category;
            this.description = description;
            this.additionalRemarks = additionalRemarks;
            this.timestamp = timestamp;
            this.profileImageUrl = profileImageUrl;
            this.createdAt = createdAt;
        }

        public String getReportId() {
            return reportId;
        }

        public String getProfileImageUrl() {
            return profileImageUrl;
        }

        public String getImageUrl() {
            return imageUrl;
        }

        public void setImageUrl(String imageUrl) {
            this.imageUrl = imageUrl;
        }
    }
}
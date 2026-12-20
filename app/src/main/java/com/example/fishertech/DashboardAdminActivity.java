package com.example.fishertech;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.cardview.widget.CardView;
import androidx.core.content.ContextCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;
import org.json.JSONException;
import org.json.JSONObject;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class DashboardAdminActivity extends AppCompatActivity {

    private TextView tvMainTemp, tvWaterQuality, tvWaveHeight, tvWaterTemp, tvCondition, tvDate;
    private TextView tvReportUserName, tvReportCategory, tvAnnouncementMessage, tvReportAdditional, tvAnnouncementTime;
    private ImageView ivWeatherIcon, ivReportAuthorProfile;
    private TextView tvUserCount, tvReportCount, tvBuoyCount;
    private LinearLayout layoutActivityLog;
    private SwipeRefreshLayout swipeRefreshLayout;

    private View btnNotification;
    private BottomNavigationView bottomNav;
    private CardView cardBuoyPhoto, cardUsers, cardActiveBuoys, cardReports, cardRecentAnnouncement, cardFishCatch;

    private DatabaseReference mDatabaseSensors;
    private DatabaseReference mRefUsers;
    private DatabaseReference mRefReports;
    private DatabaseReference mRefBuoys;

    private DatabaseReference notifRef;
    private ValueEventListener badgeListener;
    private BottomNavigationBadgeListener bottomNavigationBadgeListener;

    private final String API_KEY = "1cb64f7a9c1182e1511454b51eb047e9";
    private final String LAT = "14.4506";
    private final String LON = "120.9358";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard_admin);

        initViews();
        setCurrentDate();

        mDatabaseSensors = FirebaseDatabase.getInstance().getReference("FisherTech/sensors");
        mRefUsers = FirebaseDatabase.getInstance().getReference("FisherTech/Users");
        mRefReports = FirebaseDatabase.getInstance().getReference("reports");
        mRefBuoys = FirebaseDatabase.getInstance().getReference("FisherTech/boya_images");
        notifRef = FirebaseDatabase.getInstance().getReference().child("FisherTech").child("notifications");

        fetchRealtimeData();
        fetchLiveWeather();
        fetchLatestAnnouncement();

        if (swipeRefreshLayout != null) {
            swipeRefreshLayout.setOnRefreshListener(() -> {
                fetchLiveWeather();
                fetchLatestAnnouncement();
                updateActivityLog();
                swipeRefreshLayout.setRefreshing(false);
            });
        }

        setupNotification();
        setupCardClicks();
        setupNavigation();
        bottomNavigationBadgeListener = new BottomNavigationBadgeListener(this, bottomNav);
    }

    @Override
    protected void onStart() {
        super.onStart();
        startBadgeListener();
        if (bottomNavigationBadgeListener != null) {
            bottomNavigationBadgeListener.start();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        stopBadgeListener();
        if (bottomNavigationBadgeListener != null) {
            bottomNavigationBadgeListener.stop();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (bottomNav != null) {
            bottomNav.setSelectedItemId(R.id.nav_home);
        }
        startBadgeListener();
    }

    private void startBadgeListener() {
        if (badgeListener != null || notifRef == null) return;

        badgeListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                long lastSeen = Notificationprefs.getLastSeen(DashboardAdminActivity.this);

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
        TextView tvBadge = findViewById(R.id.tvNotificationBadge);

        if (tvBadge == null) {
            View toolbarView = findViewById(R.id.toolbar);
            if (toolbarView != null) {
                tvBadge = toolbarView.findViewById(R.id.tvNotificationBadge);
            }
        }

        if (tvBadge == null && btnNotification != null) {
            tvBadge = btnNotification.findViewById(R.id.tvNotificationBadge);
        }

        if (tvBadge == null) return;

        if (unreadCount > 0) {
            tvBadge.setVisibility(View.VISIBLE);
            tvBadge.setText(unreadCount > 99 ? "99+" : String.valueOf(unreadCount));
            tvBadge.bringToFront();
        } else {
            tvBadge.setVisibility(View.GONE);
        }
    }

    private void initViews() {
        tvMainTemp = findViewById(R.id.tvMainTemp);
        tvWaveHeight = findViewById(R.id.tvWaveHeight);
        tvWaterQuality = findViewById(R.id.tvWaterQuality);
        tvWaterTemp = findViewById(R.id.tvWaterTemp);
        tvCondition = findViewById(R.id.tvCondition);
        tvDate = findViewById(R.id.tvDate);
        ivWeatherIcon = findViewById(R.id.ivWeatherIcon);
        tvUserCount = findViewById(R.id.tvUserCount);
        tvReportCount = findViewById(R.id.tvReportCount);
        tvBuoyCount = findViewById(R.id.tvBuoyCount);

        tvReportUserName = findViewById(R.id.tvReportUserName);
        tvReportCategory = findViewById(R.id.tvReportCategory);
        tvAnnouncementMessage = findViewById(R.id.tvAnnouncementMessage);
        tvReportAdditional = findViewById(R.id.tvReportAdditional);
        tvAnnouncementTime = findViewById(R.id.tvAnnouncementTime);
        ivReportAuthorProfile = findViewById(R.id.ivReportAuthorProfile);

        layoutActivityLog = findViewById(R.id.layoutActivityLog);
        bottomNav = findViewById(R.id.bottomNav);
        cardBuoyPhoto = findViewById(R.id.cardBuoyPhoto);
        cardUsers = findViewById(R.id.cardUsers);
        cardActiveBuoys = findViewById(R.id.cardActiveBuoys);
        cardReports = findViewById(R.id.cardReports);
        cardRecentAnnouncement = findViewById(R.id.cardRecentAnnouncement);
        cardFishCatch = findViewById(R.id.cardFishCatch);
        swipeRefreshLayout = findViewById(R.id.swipeRefreshLayout);

        View toolbarView = findViewById(R.id.toolbar);
        if (toolbarView != null) {
            btnNotification = toolbarView.findViewById(R.id.btnNotificationContainer);
            if (btnNotification == null) {
                btnNotification = toolbarView.findViewById(R.id.notification);
            }
        }
        if (btnNotification == null) {
            btnNotification = findViewById(R.id.btnNotificationContainer);
            if (btnNotification == null) {
                btnNotification = findViewById(R.id.notification);
            }
        }
    }

    private void setCurrentDate() {
        if (tvDate != null) {
            String currentDate = new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(new Date());
            tvDate.setText(currentDate);
        }
    }

    private void fetchLatestAnnouncement() {
        mRefReports.orderByChild("created_at").limitToLast(1).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    for (DataSnapshot snap : snapshot.getChildren()) {
                        String uid = snap.child("uid").getValue(String.class);
                        String storedProfileUrl = snap.child("profileImageUrl").getValue(String.class);
                        final String reportProfileUrl = storedProfileUrl != null
                                ? storedProfileUrl : snap.child("profile_pic").getValue(String.class);

                        String category = snap.child("type").getValue(String.class);
                        if (category == null) category = snap.child("category").getValue(String.class);

                        String description = snap.child("description").getValue(String.class);

                        String additionalRemarks = snap.child("additional_remarks").getValue(String.class);
                        if (additionalRemarks == null) additionalRemarks = snap.child("additional").getValue(String.class);

                        Long createdAt = snap.child("created_at").getValue(Long.class);

                        if (tvReportCategory != null) {
                            tvReportCategory.setText(category != null ? category : "Ulat sa Dagat");
                        }
                        if (tvAnnouncementMessage != null) {
                            tvAnnouncementMessage.setText(description != null ? description : "Walang detalye.");
                        }

                        if (tvReportAdditional != null) {
                            if (additionalRemarks != null && !additionalRemarks.isEmpty()) {
                                tvReportAdditional.setText(additionalRemarks);
                                tvReportAdditional.setVisibility(View.VISIBLE);
                            } else {
                                tvReportAdditional.setVisibility(View.GONE);
                            }
                        }

                        if (tvAnnouncementTime != null && createdAt != null) {
                            SimpleDateFormat sdf = new SimpleDateFormat("h:mm a", Locale.getDefault());
                            tvAnnouncementTime.setText(sdf.format(new Date(createdAt)));
                        } else if (tvAnnouncementTime != null) {
                            tvAnnouncementTime.setText("Kamakailan lang");
                        }

                        if (uid != null) {
                            DatabaseReference userRef = FirebaseDatabase.getInstance().getReference()
                                    .child("FisherTech").child("Users").child(uid);
                            userRef.addListenerForSingleValueEvent(new ValueEventListener() {
                                @Override
                                public void onDataChange(@NonNull DataSnapshot userSnap) {
                                    String name = userSnap.child("name").getValue(String.class);
                                    String profileImageUrl = reportProfileUrl != null
                                            ? reportProfileUrl
                                            : userSnap.child("profile_pic").getValue(String.class);
                                    if (tvReportUserName != null) {
                                        tvReportUserName.setText(name != null ? name : "Mangingisda");
                                    }
                                    loadReportAuthorProfile(profileImageUrl);
                                }

                                @Override
                                public void onCancelled(@NonNull DatabaseError error) {
                                    if (tvReportUserName != null) tvReportUserName.setText("Mangingisda");
                                    loadReportAuthorProfile(null);
                                }
                            });
                        } else {
                            if (tvReportUserName != null) tvReportUserName.setText("Mangingisda");
                            loadReportAuthorProfile(reportProfileUrl);
                        }
                    }
                } else {
                    if (tvReportUserName != null) tvReportUserName.setText("Walang Ulat");
                    loadReportAuthorProfile(null);
                    if (tvReportCategory != null) tvReportCategory.setText("");
                    if (tvAnnouncementMessage != null) tvAnnouncementMessage.setText("Wala pang nai-post na ulat.");
                    if (tvReportAdditional != null) tvReportAdditional.setVisibility(View.GONE);
                    if (tvAnnouncementTime != null) tvAnnouncementTime.setText("");
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void loadReportAuthorProfile(String profileImageUrl) {
        if (ivReportAuthorProfile == null) return;
        Glide.with(this)
                .load(profileImageUrl)
                .circleCrop()
                .placeholder(R.drawable.ic_user_placeholder)
                .error(R.drawable.ic_user_placeholder)
                .into(ivReportAuthorProfile);
    }

    private void fetchLiveWeather() {
        String url = "https://api.openweathermap.org/data/2.5/weather?lat=" + LAT + "&lon=" + LON + "&appid=" + API_KEY + "&units=metric&lang=en";

        JsonObjectRequest jsonObjectRequest = new JsonObjectRequest(Request.Method.GET, url, null,
                response -> {
                    try {
                        JSONObject main = response.getJSONObject("main");
                        double temp = main.getDouble("temp");
                        double tempMax = main.getDouble("temp_max");
                        double tempMin = main.getDouble("temp_min");

                        String weatherDesc = response.getJSONArray("weather")
                                .getJSONObject(0).getString("description");

                        String iconCode = response.getJSONArray("weather")
                                .getJSONObject(0).getString("icon");
                        setWeatherIcon(iconCode);

                        String lowerDesc = weatherDesc.toLowerCase(Locale.ROOT);
                        String tagalogDesc;
                        if (lowerDesc.contains("light rain")) {
                            tagalogDesc = "Mahinang ulan";
                        } else if (lowerDesc.contains("moderate rain")) {
                            tagalogDesc = "Katamtamang ulan";
                        } else if (lowerDesc.contains("heavy intensity rain") || lowerDesc.contains("heavy rain")) {
                            tagalogDesc = "Malakas na ulan";
                        } else if (lowerDesc.contains("clear sky")) {
                            tagalogDesc = "Maliwanag";
                        } else if (lowerDesc.contains("few clouds") || lowerDesc.contains("scattered clouds") || lowerDesc.contains("broken clouds") || lowerDesc.contains("overcast clouds")) {
                            tagalogDesc = "Maulap";
                        } else if (lowerDesc.contains("thunderstorm")) {
                            tagalogDesc = "Bagyo / Pagkidlat";
                        } else {
                            tagalogDesc = weatherDesc.substring(0, 1).toUpperCase() + weatherDesc.substring(1);
                        }

                        if (tvMainTemp != null) {
                            tvMainTemp.setText(Math.round(temp) + "°");
                        }
                        if (tvCondition != null) {
                            tvCondition.setText(tagalogDesc + " • H:" + Math.round(tempMax) + "° L:" + Math.round(tempMin) + "°");
                        }

                        triggerWeatherAlertIfNeeded(lowerDesc, tagalogDesc, temp);

                    } catch (JSONException e) {
                        Log.e("WeatherError", "JSON parsing error: " + e.getMessage());
                    }
                },
                error -> Log.e("WeatherError", "Volley error: " + error.getMessage())
        );

        RequestQueue queue = Volley.newRequestQueue(this);
        queue.add(jsonObjectRequest);
    }

    private void triggerWeatherAlertIfNeeded(String lowerDesc, String tagalogCondition, double temp) {
        SharedPreferences prefs = getSharedPreferences("FisherTechPrefs", MODE_PRIVATE);
        boolean isWeatherAlertEnabled = prefs.getBoolean("admin_weather_alerts_enabled", true);
        if (!isWeatherAlertEnabled) return;

        boolean isHeavyRainOrStorm = lowerDesc.contains("heavy intensity rain")
                || lowerDesc.contains("heavy rain")
                || lowerDesc.contains("thunderstorm");

        if (!isHeavyRainOrStorm) return;

        long hourBucket = System.currentTimeMillis() / (60 * 60 * 1000L);
        String notifKey = "weather_alert_" + hourBucket;

        DatabaseReference notifNode = FirebaseDatabase.getInstance()
                .getReference("FisherTech").child("notifications").child(notifKey);

        notifNode.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) {
                    long now = System.currentTimeMillis();
                    Map<String, Object> alertMap = new HashMap<>();
                    alertMap.put("title", "BABALA: " + tagalogCondition + "!");
                    alertMap.put("message", "May " + tagalogCondition.toLowerCase(Locale.ROOT)
                            + " sa lugar (" + Math.round(temp) + "°C). Mag-ingat sa paglaot.");
                    alertMap.put("created_at", now);
                    alertMap.put("type", "weather_alert");
                    alertMap.put("target", "all");
                    notifNode.setValue(alertMap);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e("WeatherAlert", "Failed to save weather alert: " + error.getMessage());
            }
        });
    }

    private void setWeatherIcon(String iconCode) {
        if (ivWeatherIcon == null) return;

        switch (iconCode) {
            case "01d":
            case "01n":
                ivWeatherIcon.setImageResource(R.drawable.sunny);
                break;
            case "02d":
            case "02n":
            case "03d":
            case "03n":
            case "04d":
            case "04n":
                ivWeatherIcon.setImageResource(R.drawable.cloudy);
                break;
            case "09d":
            case "09n":
            case "10d":
            case "10n":
                ivWeatherIcon.setImageResource(R.drawable.rainy);
                break;
            case "11d":
            case "11n":
                ivWeatherIcon.setImageResource(R.drawable.thunderstorm);
                break;
            case "50d":
            case "50n":
                ivWeatherIcon.setImageResource(R.drawable.foggy);
                break;
            default:
                ivWeatherIcon.setImageResource(R.drawable.sunny);
                break;
        }
    }

    private void fetchRealtimeData() {
        mDatabaseSensors.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) {
                    resetWaterReadings();
                    return;
                }

                Object heightVal = snapshot.child("taas_tubig").getValue();
                Object qualityVal = snapshot.child("kalidad_tubig").getValue();
                Object tempVal = snapshot.child("temperatura_tubig").getValue();
                Double waterLevelCm = parseSensorValue(heightVal);
                Double tempC = parseSensorValue(tempVal);

                if (heightVal == null || qualityVal == null || tempVal == null
                        || waterLevelCm == null || tempC == null
                        || Double.isNaN(waterLevelCm) || Double.isInfinite(waterLevelCm)
                        || waterLevelCm < 5.0
                        || !(tempC > -50.0 && tempC < 60.0 && tempC != -127.0)) {
                    resetWaterReadings();
                    return;
                }

                if (tvWaveHeight != null) tvWaveHeight.setText(heightVal + " cm");
                if (tvWaterQuality != null) tvWaterQuality.setText(qualityVal.toString());
                if (tvWaterTemp != null) tvWaterTemp.setText(tempVal + "°C");
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e("FirebaseError", "Sensor data listener cancelled: " + error.getMessage());
                resetWaterReadings();
            }
        });

        mRefUsers.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (tvUserCount != null) tvUserCount.setText(String.valueOf(snapshot.getChildrenCount()));
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });

        mRefReports.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (tvReportCount != null) {
                    long count = snapshot.getChildrenCount();
                    tvReportCount.setText(String.valueOf(count));
                }
                fetchLatestAnnouncement();
                updateActivityLog();
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });

        mRefBuoys.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (tvBuoyCount != null) tvBuoyCount.setText(String.valueOf(snapshot.getChildrenCount()));
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private Double parseSensorValue(Object value) {
        if (value instanceof Number) return ((Number) value).doubleValue();
        if (value instanceof String) {
            try {
                return Double.parseDouble((String) value);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private void resetWaterReadings() {
        if (tvWaveHeight != null) tvWaveHeight.setText("-- cm");
        if (tvWaterQuality != null) tvWaterQuality.setText("N/A");
        if (tvWaterTemp != null) tvWaterTemp.setText("--°C");
    }

    private void updateActivityLog() {
        if (layoutActivityLog != null) {
            mRefReports.orderByChild("created_at").limitToLast(1).addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    layoutActivityLog.removeAllViews();
                    TextView logEntry = new TextView(DashboardAdminActivity.this);

                    if (snapshot.exists()) {
                        for (DataSnapshot snap : snapshot.getChildren()) {
                            Long createdAt = snap.child("created_at").getValue(Long.class);
                            String timeString = "Kamakailan lang";
                            if (createdAt != null) {
                                SimpleDateFormat sdf = new SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault());
                                timeString = sdf.format(new Date(createdAt));
                            }
                            logEntry.setText("Pinakahuling Aktibidad: May natanggap na ulat noong " + timeString + ".");
                        }
                    } else {
                        logEntry.setText("Walang natanggap na bagong ulat o aktibidad sa kasalukuyan.");
                    }

                    logEntry.setTextColor(ContextCompat.getColor(DashboardAdminActivity.this, android.R.color.black));
                    logEntry.setPadding(20, 20, 20, 20);
                    logEntry.setTextSize(13);
                    layoutActivityLog.addView(logEntry);
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {}
            });
        }
    }

    private void setupNotification() {
        if (btnNotification != null) {
            btnNotification.setOnClickListener(v -> {
                startActivity(new Intent(DashboardAdminActivity.this, NotificationActivity.class));
            });
        }
    }

    private void setupCardClicks() {
        if (cardActiveBuoys != null) {
            cardActiveBuoys.setOnClickListener(v -> {
                Intent intent = new Intent(DashboardAdminActivity.this, AdminLocationActivity.class);
                startActivity(intent);
            });
        }

        if (cardReports != null) {
            cardReports.setOnClickListener(v -> {
                Intent intent = new Intent(DashboardAdminActivity.this, AdminReportsActivity.class);
                startActivity(intent);
            });
        }
        if (cardBuoyPhoto != null) {
            cardBuoyPhoto.setOnClickListener(v -> {
                startActivity(new Intent(DashboardAdminActivity.this, BuoyViewActivity.class));
            });
        }
        if (cardFishCatch != null) {
            cardFishCatch.setOnClickListener(v -> {
                startActivity(new Intent(DashboardAdminActivity.this, FishCatchActivity.class));
            });
        }
        if (cardUsers != null) {
            cardUsers.setOnClickListener(v -> {
                startActivity(new Intent(DashboardAdminActivity.this, UserManagementActivity.class));
            });
        }
    }

    private void setupNavigation() {
        if (bottomNav != null) {
            bottomNav.setSelectedItemId(R.id.nav_home);
            bottomNav.setOnItemSelectedListener(item -> {
                int id = item.getItemId();
                if (id == R.id.nav_home) return true;

                Intent intent = null;
                if (id == R.id.nav_location) intent = new Intent(this, AdminLocationActivity.class);
                else if (id == R.id.nav_chat) intent = new Intent(this, AdminChatActivity.class);
                else if (id == R.id.nav_report) intent = new Intent(this, AdminReportsActivity.class);
                else if (id == R.id.nav_profile) intent = new Intent(this, AdminProfileActivity.class);

                if (intent != null) {
                    startActivity(intent);
                    overridePendingTransition(0, 0);
                    return true;
                }
                return false;
            });
        }
    }
}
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
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;
import org.json.JSONException;
import org.json.JSONObject;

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

public class DashboardActivity extends AppCompatActivity {

    private TextView tvMainTemp, tvWaterQuality, tvWaveHeight, tvWaterTemp, tvCondition, tvDate;
    private TextView tvReportUserName, tvReportCategory, tvAnnouncementMessage, tvReportAdditional, tvAnnouncementTime;
    private ImageView ivWeatherIcon, ivReportAuthorProfile;
    private BottomNavigationView bottomNav;
    private CardView cardBuoyPhoto, cardRecentAnnouncement, cardFishCatch;
    private SwipeRefreshLayout swipeRefreshLayout;

    private DatabaseReference mDatabaseSensors, mDatabaseReports;

    // ✅ Iisang listener lang para sa badge (hindi na dumadami kada onResume/refresh)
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
        setContentView(R.layout.activity_dashboard);

        initViews();
        setCurrentDate();

        mDatabaseSensors = FirebaseDatabase.getInstance().getReference("FisherTech/sensors");
        mDatabaseReports = FirebaseDatabase.getInstance().getReference("reports");
        notifRef = FirebaseDatabase.getInstance().getReference().child("FisherTech").child("notifications");

        fetchRealtimeData();
        fetchLiveWeather();
        fetchLatestAnnouncement();

        // ✅ Swipe-to-Refresh Listener
        if (swipeRefreshLayout != null) {
            swipeRefreshLayout.setOnRefreshListener(() -> {
                fetchLiveWeather();
                fetchLatestAnnouncement();
                swipeRefreshLayout.setRefreshing(false);
            });
        }

        if (cardBuoyPhoto != null) {
            cardBuoyPhoto.setOnClickListener(v -> {
                startActivity(new Intent(DashboardActivity.this, BuoyViewActivity.class));
            });
        }

        // ✅ Click listener para sa Mga Huli ng Isda card
        if (cardFishCatch != null) {
            cardFishCatch.setOnClickListener(v -> {
                startActivity(new Intent(DashboardActivity.this, FishCatchActivity.class));
            });
        }

        // ✅ Pag-click sa Abiso button sa loob ng custom toolbar
        View toolbarView = findViewById(R.id.toolbar);
        if (toolbarView != null) {
            LinearLayout btnNotifContainer = toolbarView.findViewById(R.id.btnNotificationContainer);
            if (btnNotifContainer != null) {
                btnNotifContainer.setOnClickListener(v -> {
                    startActivity(new Intent(DashboardActivity.this, NotificationActivity.class));
                });
            }
        }

        setupNavigation();
        bottomNavigationBadgeListener = new BottomNavigationBadgeListener(this, bottomNav);
    }

    // ✅ Simulan ang badge listener tuwing nakikita ang screen
    @Override
    protected void onStart() {
        super.onStart();
        startBadgeListener();
        if (bottomNavigationBadgeListener != null) {
            bottomNavigationBadgeListener.start();
        }
    }

    // ✅ Itigil ang listener kapag hindi na nakikita para walang stacking/leak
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
    }

    private void initViews() {
        tvMainTemp = findViewById(R.id.tvMainTemp);
        tvWaveHeight = findViewById(R.id.tvWaveHeight);
        tvWaterQuality = findViewById(R.id.tvWindSpeed);
        tvWaterTemp = findViewById(R.id.tvWaterTemp);
        tvCondition = findViewById(R.id.tvCondition);
        tvDate = findViewById(R.id.tvDate);

        tvReportUserName = findViewById(R.id.tvReportUserName);
        tvReportCategory = findViewById(R.id.tvReportCategory);
        tvAnnouncementMessage = findViewById(R.id.tvAnnouncementMessage);
        tvReportAdditional = findViewById(R.id.tvReportAdditional);
        tvAnnouncementTime = findViewById(R.id.tvAnnouncementTime);
        ivReportAuthorProfile = findViewById(R.id.ivReportAuthorProfile);

        ivWeatherIcon = findViewById(R.id.ivWeatherIcon);
        cardBuoyPhoto = findViewById(R.id.cardBuoyPhoto);
        cardRecentAnnouncement = findViewById(R.id.cardRecentAnnouncement);
        cardFishCatch = findViewById(R.id.cardFishCatch);
        bottomNav = findViewById(R.id.bottomNav);

        swipeRefreshLayout = findViewById(R.id.swipeRefreshLayout);
    }

    // ================== UNREAD BADGE ==================

    private void startBadgeListener() {
        if (badgeListener != null || notifRef == null) return;

        badgeListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                long lastSeen = Notificationprefs.getLastSeen(DashboardActivity.this);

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

    // ==================================================

    private void setCurrentDate() {
        if (tvDate != null) {
            String currentDate = new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(new Date());
            tvDate.setText(currentDate);
        }
    }

    private void fetchLatestAnnouncement() {
        mDatabaseReports.orderByChild("created_at").limitToLast(1).addListenerForSingleValueEvent(new ValueEventListener() {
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
                    if (tvAnnouncementMessage != null) tvAnnouncementMessage.setText("Wala pang nai-post na ulat sa kasalukuyan.");
                    if (tvReportAdditional != null) tvReportAdditional.setVisibility(View.GONE);
                    if (tvAnnouncementTime != null) tvAnnouncementTime.setText("");
                }

                if (swipeRefreshLayout != null) {
                    swipeRefreshLayout.setRefreshing(false);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (tvAnnouncementMessage != null) {
                    tvAnnouncementMessage.setText("Nabigong i-load ang ulat.");
                }
                if (swipeRefreshLayout != null) {
                    swipeRefreshLayout.setRefreshing(false);
                }
            }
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
        boolean isWeatherAlertEnabled = prefs.getBoolean("weather_alerts_enabled", true);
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

    private void setupNavigation() {
        if (bottomNav != null) {
            bottomNav.setSelectedItemId(R.id.nav_home);
            bottomNav.setOnItemSelectedListener(item -> {
                int id = item.getItemId();
                if (id == R.id.nav_home) return true;

                Intent intent = null;
                if (id == R.id.nav_location) intent = new Intent(this, LocationActivity.class);
                else if (id == R.id.nav_chat) intent = new Intent(this, ChatActivity.class);
                else if (id == R.id.nav_report) intent = new Intent(this, ReportActivity.class);
                else if (id == R.id.nav_profile) intent = new Intent(this, ProfileActivity.class);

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
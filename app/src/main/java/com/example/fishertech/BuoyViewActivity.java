package com.example.fishertech;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import java.util.ArrayList;
import java.util.List;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BuoyViewActivity extends AppCompatActivity {

    private RecyclerView rvBuoyList;
    private BuoyAdapter adapter;
    private List<BuoyModel> buoyList;
    private static final String TAG = "BuoyViewDebug";

    // Supabase Secret Key
    private final String secretKey = "sb_secret_eMtJB80qGyRT5O3_v-vMPw_dGqJH9kk";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_buoy_view);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        rvBuoyList = findViewById(R.id.rvBuoyList);
        rvBuoyList.setLayoutManager(new LinearLayoutManager(this));

        buoyList = new ArrayList<>();
        adapter = new BuoyAdapter(buoyList, this);
        rvBuoyList.setAdapter(adapter);

        MaterialButton btnRefresh = findViewById(R.id.btnRefresh);
        btnRefresh.setOnClickListener(v -> fetchBuoyImagesFromSupabase());

        fetchBuoyImagesFromSupabase();
    }

    private void fetchBuoyImagesFromSupabase() {
        // 💡 Pwede mong palitan ang 'fish-bucket' ng 'security-bucket' kung doon mo ilalagay ang mga larawan ng boya
        String bucketName = "fish-bucket";
        String supabaseListUrl = "https://kwjlpljmxffittpkhbyz.supabase.co/storage/v1/object/list/" + bucketName;

        ExecutorService executor = Executors.newSingleThreadExecutor();
        executor.execute(() -> {
            try {
                URL url = new URL(supabaseListUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("apikey", secretKey);
                conn.setRequestProperty("Authorization", "Bearer " + secretKey);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);

                String jsonBody = "{\n" +
                        "  \"prefix\": \"\",\n" +
                        "  \"limit\": 100,\n" +
                        "  \"offset\": 0,\n" +
                        "  \"sortBy\": {\n" +
                        "    \"column\": \"name\",\n" +
                        "    \"order\": \"desc\"\n" +
                        "  }\n" +
                        "}";

                conn.getOutputStream().write(jsonBody.getBytes());
                conn.getOutputStream().flush();
                conn.getOutputStream().close();

                int responseCode = conn.getResponseCode();
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    StringBuilder result = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        result.append(line);
                    }
                    reader.close();

                    JSONArray jsonArray = new JSONArray(result.toString());
                    buoyList.clear();

                    for (int i = 0; i < jsonArray.length(); i++) {
                        JSONObject obj = jsonArray.getJSONObject(i);
                        String fileName = obj.getString("name");

                        if (fileName.equals(".emptyFolderPlaceholder")) continue;

                        long createdAt = System.currentTimeMillis();

                        // Public URL ng larawan batay sa napiling bucket
                        String publicUrl = "https://kwjlpljmxffittpkhbyz.supabase.co/storage/v1/object/public/" + bucketName + "/" + fileName;

                        buoyList.add(new BuoyModel(publicUrl, "Boya 1", createdAt));
                    }

                    runOnUiThread(() -> adapter.notifyDataSetChanged());
                } else {
                    runOnUiThread(() -> Toast.makeText(BuoyViewActivity.this, "Error fetching: " + responseCode, Toast.LENGTH_SHORT).show());
                }
                conn.disconnect();
            } catch (Exception e) {
                Log.e(TAG, "Exception: " + e.getMessage());
                runOnUiThread(() -> Toast.makeText(BuoyViewActivity.this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    // --- MODEL CLASS ---
    public static class BuoyModel {
        public String image_url, location;
        public Long captured_at;
        public BuoyModel() {}
        public BuoyModel(String url, String loc, Long time) {
            this.image_url = url; this.location = loc; this.captured_at = time;
        }
    }

    // --- ADAPTER CLASS ---
    private class BuoyAdapter extends RecyclerView.Adapter<BuoyAdapter.ViewHolder> {
        private List<BuoyModel> list;
        private AppCompatActivity activity;

        public BuoyAdapter(List<BuoyModel> list, AppCompatActivity activity) {
            this.list = list;
            this.activity = activity;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_buoy_card, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            BuoyModel item = list.get(position);

            holder.tvLocation.setText(item.location != null ? item.location : "Boya 1");

            if (item.captured_at != null && item.captured_at > 0) {
                SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy - hh:mm a", Locale.getDefault());
                String dateString = sdf.format(new Date(item.captured_at));
                holder.tvTimestamp.setText("Petsa: " + dateString);
            } else {
                holder.tvTimestamp.setText("Petsa: N/A");
            }

            Glide.with(activity)
                    .load(item.image_url)
                    .placeholder(android.R.drawable.ic_menu_gallery)
                    .error(android.R.drawable.stat_notify_error)
                    .into(holder.ivBuoyCapture);
        }

        @Override public int getItemCount() { return list.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            ImageView ivBuoyCapture;
            TextView tvLocation, tvTimestamp;
            ViewHolder(View v) {
                super(v);
                ivBuoyCapture = v.findViewById(R.id.ivBuoyCapture);
                tvLocation = v.findViewById(R.id.tvLocation);
                tvTimestamp = v.findViewById(R.id.tvTimestamp);
            }
        }
    }
}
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

public class FishCatchActivity extends AppCompatActivity {

    private RecyclerView rvFishList;
    private FishAdapter adapter;
    private List<FishModel> fishList;
    private static final String TAG = "FishCatchDebug";

    // Ilagay ang SUPABASE_ANON_KEY sa local.properties at i-expose sa BuildConfig
    private final String supabaseKey = BuildConfig.SUPABASE_ANON_KEY;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fish_catch);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        rvFishList = findViewById(R.id.rvFishList);
        rvFishList.setLayoutManager(new LinearLayoutManager(this));

        fishList = new ArrayList<>();
        adapter = new FishAdapter(fishList, this);
        rvFishList.setAdapter(adapter);

        MaterialButton btnRefresh = findViewById(R.id.btnRefresh);
        btnRefresh.setOnClickListener(v -> fetchFishImagesFromSupabase());

        fetchFishImagesFromSupabase();
    }

    private void fetchFishImagesFromSupabase() {
        String bucketName = "fish-bucket";
        String supabaseListUrl = "https://kwjlpljmxffittpkhbyz.supabase.co/storage/v1/object/list/" + bucketName;

        ExecutorService executor = Executors.newSingleThreadExecutor();
        executor.execute(() -> {
            try {
                URL url = new URL(supabaseListUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("apikey", supabaseKey);
                conn.setRequestProperty("Authorization", "Bearer " + supabaseKey);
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
                    fishList.clear();

                    for (int i = 0; i < jsonArray.length(); i++) {
                        JSONObject obj = jsonArray.getJSONObject(i);
                        String fileName = obj.getString("name");

                        if (fileName.equals(".emptyFolderPlaceholder")) continue;

                        long createdAt = System.currentTimeMillis();
                        String publicUrl = "https://kwjlpljmxffittpkhbyz.supabase.co/storage/v1/object/public/" + bucketName + "/" + fileName;

                        fishList.add(new FishModel(publicUrl, "Huli sa Dagat", createdAt));
                    }

                    runOnUiThread(() -> adapter.notifyDataSetChanged());
                } else {
                    runOnUiThread(() -> Toast.makeText(FishCatchActivity.this, "Error fetching: " + responseCode, Toast.LENGTH_SHORT).show());
                }
                conn.disconnect();
            } catch (Exception e) {
                Log.e(TAG, "Exception: " + e.getMessage());
                runOnUiThread(() -> Toast.makeText(FishCatchActivity.this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    public static class FishModel {
        public String image_url, location;
        public Long captured_at;
        public FishModel() {}
        public FishModel(String url, String loc, Long time) {
            this.image_url = url; this.location = loc; this.captured_at = time;
        }
    }

    private class FishAdapter extends RecyclerView.Adapter<FishAdapter.ViewHolder> {
        private List<FishModel> list;
        private AppCompatActivity activity;

        public FishAdapter(List<FishModel> list, AppCompatActivity activity) {
            this.list = list;
            this.activity = activity;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_fish_card, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            FishModel item = list.get(position);

            holder.tvLocation.setText(item.location != null ? item.location : "Huli sa Dagat");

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
                    .into(holder.ivFishCapture);
            holder.ivFishCapture.setOnClickListener(
                    view -> ImageZoomDialog.show(activity, item.image_url));
        }

        @Override public int getItemCount() { return list.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            ImageView ivFishCapture;
            TextView tvLocation, tvTimestamp;
            ViewHolder(View v) {
                super(v);
                ivFishCapture = v.findViewById(R.id.ivFishCapture);
                tvLocation = v.findViewById(R.id.tvLocation);
                tvTimestamp = v.findViewById(R.id.tvTimestamp);
            }
        }
    }
}
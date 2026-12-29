package com.example.fishertech;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class LocationHistoryBottomSheet {

    public interface OnSpotSelectedListener {
        void onSpotSelected(SavedSpot spot);
    }

    private LocationHistoryBottomSheet() {
    }

    public static void show(Context context, List<SavedSpot> spots,
                            OnSpotSelectedListener listener) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View content = LayoutInflater.from(context)
                .inflate(R.layout.dialog_location_history, null, false);
        dialog.setContentView(content);

        TextView closeButton = content.findViewById(R.id.btnCloseLocationHistory);
        TextView emptyView = content.findViewById(R.id.tvLocationHistoryEmpty);
        EditText searchField = content.findViewById(R.id.etLocationHistorySearch);
        RecyclerView recyclerView = content.findViewById(R.id.rvLocationHistory);
        closeButton.setOnClickListener(view -> dialog.dismiss());

        recyclerView.setLayoutManager(new LinearLayoutManager(context));
        HistoryAdapter adapter = new HistoryAdapter(spots, spot -> {
            dialog.dismiss();
            if (listener != null) listener.onSpotSelected(spot);
        });
        recyclerView.setAdapter(adapter);
        updateEmptyState(spots.isEmpty(), emptyView, recyclerView);
        searchField.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                adapter.filter(s.toString());
                updateEmptyState(adapter.getItemCount() == 0, emptyView, recyclerView);
                emptyView.setText(spots.isEmpty()
                        ? "Wala pang saved spots."
                        : "Walang nahanap na spot.");
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        dialog.show();
    }

    private static void updateEmptyState(boolean isEmpty, TextView emptyView,
                                         RecyclerView recyclerView) {
        emptyView.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        recyclerView.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }

    private static final class HistoryAdapter
            extends RecyclerView.Adapter<HistoryAdapter.SpotViewHolder> {
        private final List<SavedSpot> allSpots;
        private final List<SavedSpot> filteredSpots;
        private final OnSpotSelectedListener listener;

        HistoryAdapter(List<SavedSpot> spots, OnSpotSelectedListener listener) {
            this.allSpots = new ArrayList<>(spots);
            Collections.sort(this.allSpots, (first, second) -> {
                Long firstDate = first.archivedAt != null ? first.archivedAt : first.createdAt;
                Long secondDate = second.archivedAt != null ? second.archivedAt : second.createdAt;
                if (firstDate == null) return secondDate == null ? 0 : 1;
                if (secondDate == null) return -1;
                return secondDate.compareTo(firstDate);
            });
            this.filteredSpots = new ArrayList<>(this.allSpots);
            this.listener = listener;
        }

        void filter(String query) {
            String normalizedQuery = query.trim().toLowerCase(Locale.ROOT);
            filteredSpots.clear();
            for (SavedSpot spot : allSpots) {
                if (matches(spot, normalizedQuery)) filteredSpots.add(spot);
            }
            notifyDataSetChanged();
        }

        private boolean matches(SavedSpot spot, String query) {
            if (query.isEmpty()) return true;
            String name = spot.name != null ? spot.name : "";
            String buoy = spot.assignedBuoy != null ? spot.assignedBuoy : "";
            String coordinates = String.format(Locale.getDefault(),
                    "%.4f° N, %.4f° E", spot.latitude, spot.longitude);
            return name.toLowerCase(Locale.ROOT).contains(query)
                    || buoy.toLowerCase(Locale.ROOT).contains(query)
                    || coordinates.toLowerCase(Locale.ROOT).contains(query)
                    || String.format(Locale.ROOT, "%.4f", spot.latitude).contains(query)
                    || String.format(Locale.ROOT, "%.4f", spot.longitude).contains(query);
        }

        @NonNull
        @Override
        public SpotViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_location_history, parent, false);
            return new SpotViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull SpotViewHolder holder, int position) {
            SavedSpot spot = filteredSpots.get(position);
            holder.spotName.setText(spot.name != null && !spot.name.trim().isEmpty()
                    ? spot.name : "Unnamed spot");
            holder.buoy.setText(spot.assignedBuoy != null && !spot.assignedBuoy.trim().isEmpty()
                    ? spot.assignedBuoy.trim() : "Custom Spot");
            holder.coordinates.setText(String.format(Locale.getDefault(),
                    "%.4f° N, %.4f° E", spot.latitude, spot.longitude));
            Long historyDate = spot.archivedAt != null ? spot.archivedAt : spot.createdAt;
            holder.date.setText(historyDate != null
                    ? new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                    .format(new Date(historyDate))
                    : "Date unavailable");
            holder.itemView.setOnClickListener(view -> listener.onSpotSelected(spot));
        }

        @Override
        public int getItemCount() {
            return filteredSpots.size();
        }

        private static final class SpotViewHolder extends RecyclerView.ViewHolder {
            final TextView spotName;
            final TextView buoy;
            final TextView coordinates;
            final TextView date;

            SpotViewHolder(@NonNull View itemView) {
                super(itemView);
                spotName = itemView.findViewById(R.id.tvHistorySpotName);
                buoy = itemView.findViewById(R.id.tvHistoryBuoy);
                coordinates = itemView.findViewById(R.id.tvHistoryCoordinates);
                date = itemView.findViewById(R.id.tvHistoryDate);
            }
        }
    }
}

package com.example.fishertech;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import java.util.List;

public class ReportAdapter extends RecyclerView.Adapter<ReportAdapter.ReportViewHolder> {

    private List<ReportActivity.ReportPost> reportList;
    private OnSaveClickListener saveClickListener;

    public interface OnSaveClickListener {
        void onSaveClick(ReportActivity.ReportPost post);
    }

    public ReportAdapter(List<ReportActivity.ReportPost> reportList, OnSaveClickListener listener) {
        this.reportList = reportList;
        this.saveClickListener = listener;
    }

    @NonNull
    @Override
    public ReportViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_report_post, parent, false);
        return new ReportViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ReportViewHolder holder, int position) {
        ReportActivity.ReportPost post = reportList.get(position);
        holder.tvUserName.setText(post.name);
        Glide.with(holder.ivAuthorProfile)
                .load(post.getProfileImageUrl())
                .circleCrop()
                .placeholder(R.drawable.ic_user_placeholder)
                .error(R.drawable.ic_user_placeholder)
                .into(holder.ivAuthorProfile);
        holder.tvCategory.setText(post.category);
        holder.tvDescription.setText(post.description);
        holder.tvTimestamp.setText(post.timestamp);

        String imageUrl = post.getImageUrl();
        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            holder.ivReportAttachedImage.setVisibility(View.VISIBLE);
            Glide.with(holder.ivReportAttachedImage)
                    .load(imageUrl)
                    .centerCrop()
                    .into(holder.ivReportAttachedImage);
            holder.ivReportAttachedImage.setOnClickListener(
                    view -> ImageZoomDialog.show(view.getContext(), imageUrl));
        } else {
            holder.ivReportAttachedImage.setImageDrawable(null);
            holder.ivReportAttachedImage.setOnClickListener(null);
            holder.ivReportAttachedImage.setVisibility(View.GONE);
        }

        if (post.additionalRemarks != null && !post.additionalRemarks.trim().isEmpty()) {
            holder.tvAdditionalRemarks.setVisibility(View.VISIBLE);
            holder.tvAdditionalRemarks.setText(post.additionalRemarks);
        } else {
            holder.tvAdditionalRemarks.setVisibility(View.GONE);
        }

        // Click listener para sa save button
        holder.btnSaveFile.setOnClickListener(v -> {
            if (saveClickListener != null) {
                saveClickListener.onSaveClick(post);
            }
        });
    }

    @Override
    public int getItemCount() {
        return reportList.size();
    }

    public static class ReportViewHolder extends RecyclerView.ViewHolder {
        TextView tvUserName, tvCategory, tvDescription, tvAdditionalRemarks, tvTimestamp;
        ImageView ivAuthorProfile, ivReportAttachedImage;
        Button btnSaveFile;

        public ReportViewHolder(@NonNull View itemView) {
            super(itemView);
            tvUserName = itemView.findViewById(R.id.tvUserName);
            ivAuthorProfile = itemView.findViewById(R.id.ivAuthorProfile);
            ivReportAttachedImage = itemView.findViewById(R.id.ivReportAttachedImage);
            tvCategory = itemView.findViewById(R.id.tvCategory);
            tvDescription = itemView.findViewById(R.id.tvDescription);
            tvAdditionalRemarks = itemView.findViewById(R.id.tvAdditionalRemarks);
            tvTimestamp = itemView.findViewById(R.id.tvTimestamp);
            btnSaveFile = itemView.findViewById(R.id.btnSaveFile);
        }
    }
}
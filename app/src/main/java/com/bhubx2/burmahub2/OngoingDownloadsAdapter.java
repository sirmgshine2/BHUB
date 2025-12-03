package com.bhubx2.burmahub2;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class OngoingDownloadsAdapter extends RecyclerView.Adapter<OngoingDownloadsAdapter.ViewHolder> {
    private final List<DownloadItem> downloads;
    private final Context context;
    private final OnDownloadActionListener actionListener;

    // Interface for handling actions (Pause, Resume, Cancel, Retry)
    public interface OnDownloadActionListener {
        void onAction(DownloadItem item, String action);
    }

    public OngoingDownloadsAdapter(Context context, List<DownloadItem> downloads, OnDownloadActionListener listener) {
        this.context = context;
        this.downloads = downloads;
        this.actionListener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.download_item, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        // Reverse the position to show newer to older items
        int reversedPosition = downloads.size() - 1 - position;
        DownloadItem item = downloads.get(reversedPosition);

        // Update file name
        holder.titleTextView.setText(item.getFileName());

        // Bind progress bar value
        holder.progressBar.setIndeterminate(false); // Disable indeterminate mode
        holder.progressBar.setProgress(item.getProgress());
        holder.progressPercentage.setText(item.getProgress() + "%");

        // Handle UI for completed downloads
        if (item.getProgress() == 100) {
            holder.progressBar.setVisibility(View.GONE); // Hide progress bar when completed
            holder.progressPercentage.setText("Completed");

            // Hide buttons when download is complete
            holder.pauseButton.setVisibility(View.GONE);
            holder.resumeButton.setVisibility(View.GONE);
            holder.cancelButton.setVisibility(View.GONE);
            holder.retryButton.setVisibility(View.GONE);
        } else {
            holder.progressBar.setVisibility(View.VISIBLE);

            // Show appropriate buttons based on download state
            if (item.isFailed()) {
                holder.retryButton.setVisibility(View.VISIBLE);
                holder.pauseButton.setVisibility(View.GONE);
                holder.resumeButton.setVisibility(View.GONE);
            } else if (item.isPaused()) {
                holder.retryButton.setVisibility(View.GONE);
                holder.pauseButton.setVisibility(View.GONE);
                holder.resumeButton.setVisibility(View.VISIBLE);
            } else {
                holder.retryButton.setVisibility(View.GONE);
                holder.pauseButton.setVisibility(View.VISIBLE);
                holder.resumeButton.setVisibility(View.GONE);
            }
            holder.cancelButton.setVisibility(View.VISIBLE);
        }

        // Handle Pause/Resume/Cancel/Retry buttons
        holder.pauseButton.setOnClickListener(v -> actionListener.onAction(item, "pause"));
        holder.resumeButton.setOnClickListener(v -> actionListener.onAction(item, "resume"));
        holder.cancelButton.setOnClickListener(v -> actionListener.onAction(item, "cancel"));
        holder.retryButton.setOnClickListener(v -> actionListener.onAction(item, "retry"));
    }

    @Override
    public int getItemCount() {
        return downloads.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView titleTextView; // File name
        TextView progressPercentage; // Progress percentage
        ProgressBar progressBar; // Progress bar
        Button pauseButton, resumeButton, cancelButton, retryButton; // Added retryButton

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            titleTextView = itemView.findViewById(R.id.titleTextView);
            progressPercentage = itemView.findViewById(R.id.progressPercentage); // New: Percentage TextView
            progressBar = itemView.findViewById(R.id.progressBar);
            pauseButton = itemView.findViewById(R.id.pauseButton);
            resumeButton = itemView.findViewById(R.id.resumeButton);
            cancelButton = itemView.findViewById(R.id.cancelButton);
            retryButton = itemView.findViewById(R.id.retryButton); // New: Retry Button
        }
    }
}

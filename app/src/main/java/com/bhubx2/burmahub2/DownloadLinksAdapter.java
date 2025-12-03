package com.bhubx2.burmahub2;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import org.checkerframework.checker.nullness.qual.NonNull;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.HashMap;
import java.util.Map;

public class DownloadLinksAdapter extends RecyclerView.Adapter<DownloadLinksAdapter.ViewHolder> {
    private final List<String> videoLinks;
    private final Context context;
    private final OnLinkClickListener linkClickListener;

    public interface OnLinkClickListener {
        void onLinkClick(String link);
    }

    public DownloadLinksAdapter(Context context, List<String> videoLinks, OnLinkClickListener listener) {
        this.context = context;
        this.videoLinks = videoLinks;
        this.linkClickListener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.recycler_item_download_link, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        String videoLink = videoLinks.get(position);
        String formattedLabel = formatDownloadLabel(videoLink); // Format the label dynamically
        holder.textView.setText(formattedLabel);
        holder.itemView.setOnClickListener(v -> linkClickListener.onLinkClick(videoLink));
    }

    @Override
    public int getItemCount() {
        return videoLinks.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView textView;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            // Reference the correct ID from recycler_item_download_link.xml
            textView = itemView.findViewById(R.id.downloadLinkTextView);
        }
    }

    // Helper method to format the download label
    private String formatDownloadLabel(String videoUrl) {
        // Define resolution mappings
        Map<String, String> resolutionMap = new HashMap<>();
        resolutionMap.put("144p", "Low");
        resolutionMap.put("240p", "Low");
        resolutionMap.put("250p", "Low");
        resolutionMap.put("360p", "Low");
        resolutionMap.put("480p", "Medium");
        resolutionMap.put("720p", "HD");
        resolutionMap.put("1080p", "FullHD");
        resolutionMap.put("1920p", "2K");
        resolutionMap.put("2160p", "4K");

        // Extract the last segment of the URL for final resolution checks
        String lastSegment = videoUrl.substring(videoUrl.lastIndexOf("/") + 1);

        // Regex patterns to detect resolutions
        Pattern standardPattern = Pattern.compile("(\\d{3,4}p)"); // Matches "720p"
        Pattern embeddedPattern = Pattern.compile("_(\\d{3,4})[Pp_]"); // Matches "_1080P_4000K"
        Pattern altPattern = Pattern.compile("(\\d{3,4})\\.m3u8"); // Matches "480.m3u8"
        Pattern fullUrlPattern = Pattern.compile("(\\d{3,4})[Pp]"); // Matches "1080P" in the entire URL

        // Check for standard resolution pattern (e.g., "720p") in the last segment
        Matcher matcher = standardPattern.matcher(lastSegment);
        if (matcher.find()) {
            String resolution = matcher.group(1);
            String label = resolutionMap.containsKey(resolution) ? resolutionMap.get(resolution) : "Video";
            return "Download (" + resolution + ") " + label;
        }

        // Check for embedded resolutions like "_1080P_" in the last segment
        matcher = embeddedPattern.matcher(lastSegment);
        if (matcher.find()) {
            String resolution = matcher.group(1) + "p"; // Convert "1080" to "1080p"
            String label = resolutionMap.containsKey(resolution) ? resolutionMap.get(resolution) : "Video";
            return "Download (" + resolution + ") " + label;
        }

        // Check for resolutions like "480.m3u8" in the last segment
        matcher = altPattern.matcher(lastSegment);
        if (matcher.find()) {
            String resolution = matcher.group(1) + "p"; // Convert "480" to "480p"
            String label = resolutionMap.containsKey(resolution) ? resolutionMap.get(resolution) : "Video";
            return "Download (" + resolution + ") " + label;
        }

        // Check the full URL for embedded resolutions like "1080P" or "720P"
        matcher = fullUrlPattern.matcher(videoUrl);
        if (matcher.find()) {
            String resolution = matcher.group(1) + "p"; // Convert "1080" to "1080p"
            String label = resolutionMap.containsKey(resolution) ? resolutionMap.get(resolution) : "Video";
            return "Download (" + resolution + ") " + label;
        }

        // If no resolution is detected, fallback to "multi=" logic
        if (videoUrl.contains("multi=")) {
            Matcher multiMatcher = Pattern.compile("multi=[^/]*?:(\\d{3,4}p):").matcher(videoUrl);
            if (multiMatcher.find()) {
                String multiResolution = multiMatcher.group(1);
                String label = resolutionMap.containsKey(multiResolution) ? resolutionMap.get(multiResolution) : "Video";
                return "Download (" + multiResolution + ") " + label;
            }
        }

        // Default case: No resolution found
        return "Download Video (Unknown)";
    }

}

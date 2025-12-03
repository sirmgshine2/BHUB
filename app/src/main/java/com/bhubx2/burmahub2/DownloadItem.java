package com.bhubx2.burmahub2;

public class DownloadItem {
    private String fileName;
    private long downloadId;
    private int progress;
    private boolean isPaused;
    private boolean isFailed; // NEW: Track failure state
    private String originalUrl;
    private long timestamp;
    private String webPageUrl;
    // Default constructor for JSON deserialization
    public DownloadItem() {
        this.progress = 0;
        this.isPaused = false;
        this.isFailed = false;
    }

    // Full-arg constructor for easier initialization
    public DownloadItem(String fileName, long downloadId, int progress, boolean isPaused, boolean isFailed, String originalUrl, long timestamp) {
        this.fileName = fileName;
        this.downloadId = downloadId;
        this.progress = progress;
        this.isPaused = isPaused;
        this.isFailed = isFailed;
        this.originalUrl = originalUrl;
        this.timestamp = timestamp;
    }

    public DownloadItem(String fileName, long downloadId) {
        this.fileName = fileName;
        this.downloadId = downloadId;
        this.progress = 0;
        this.isPaused = false;
        this.isFailed = false; // Initialize as not failed
    }

    public String getOriginalUrl() {
        return originalUrl;
    }

    public void setOriginalUrl(String originalUrl) {
        if (originalUrl == null || originalUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("Original URL cannot be null or empty");
        }
        this.originalUrl = originalUrl;
    }

    public String getWebPageUrl() {
        return webPageUrl;
    }

    public void setWebPageUrl(String webPageUrl) {
        this.webPageUrl = webPageUrl;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public long getDownloadId() {
        return downloadId;
    }

    public void setDownloadId(long downloadId) {
        this.downloadId = downloadId;
    }

    public int getProgress() {
        return progress;
    }

    public void setProgress(int progress) {
        this.progress = progress;
    }

    public boolean isPaused() {
        return isPaused;
    }

    public void setPaused(boolean paused) {
        isPaused = paused;
    }

    public boolean isFailed() {
        return isFailed;
    }

    public void setFailed(boolean failed) {
        isFailed = failed;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    // Utility method to reset state for retry
    public void resetForRetry() {
        this.isFailed = false;
        this.progress = 0;
        this.isPaused = false;
    }
}

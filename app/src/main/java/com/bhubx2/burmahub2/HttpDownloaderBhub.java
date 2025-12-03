package com.bhubx2.burmahub2;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class HttpDownloaderBhub {

    private final OkHttpClient client;
    private final Context context;
    private final Handler handler;
    private final Map<String, Call> activeHttpDownloads = new ConcurrentHashMap<>();
    private final Map<String, Boolean> cancelFlags = new ConcurrentHashMap<>();
    private final Map<String, Future<?>> downloadTasks = new ConcurrentHashMap<>();
    private final ExecutorService executorService;

    public HttpDownloaderBhub(Context context) {
        this.client = new OkHttpClient.Builder()
                .callTimeout(1800, TimeUnit.SECONDS)  // Increase call timeout for slow networks
                .connectTimeout(30, TimeUnit.SECONDS)  // Increase connection timeout
                .readTimeout(240, TimeUnit.SECONDS)  // Increase read timeout
                .writeTimeout(30, TimeUnit.SECONDS)  // Add write timeout (if necessary)
                .build();
        this.context = context;
        this.handler = new Handler(Looper.getMainLooper());
        this.executorService = Executors.newFixedThreadPool(4); // Adjust pool size as necessary
    }

    public boolean cancelDownload(String fileName) {
        synchronized (this) {
            Call call = activeHttpDownloads.get(fileName);
            if (call != null && !call.isCanceled()) {
                call.cancel();
                Log.d("HttpDownloaderBhub", "HTTP call canceled for: " + fileName);
            }

            Future<?> task = downloadTasks.get(fileName);
            if (task != null && !task.isDone()) {
                task.cancel(true);  // This will interrupt the download task
                Log.d("HttpDownloaderBhub", "Download task interrupted for: " + fileName);
            }

            cancelFlags.put(fileName, true);
            cleanupPartialFiles(fileName, true); // Preserve partial files for resume
            activeHttpDownloads.remove(fileName);
            downloadTasks.remove(fileName);
            cancelFlags.remove(fileName);

            handler.post(() -> Toast.makeText(context, "Download canceled: " + fileName, Toast.LENGTH_SHORT).show());
            return true;
        }
    }



    public void supportsResume(String url, ResumeCheckCallback callback) {
        executorService.submit(() -> {
            boolean supportsResume = false;
            try {
                Request request = new Request.Builder()
                        .url(url)
                        .head()
                        .build();

                Response response = client.newCall(request).execute();
                supportsResume = response.isSuccessful() && "bytes".equalsIgnoreCase(response.header("Accept-Ranges"));
                response.close();
            } catch (IOException e) {
                supportsResume = false;
            }

            boolean finalSupportsResume = supportsResume;
            handler.post(() -> callback.onResult(finalSupportsResume));
        });
    }

    public interface ResumeCheckCallback {
        void onResult(boolean canResume);
    }

    public void resumeDownload(String url, File existingFile, long downloadedBytes) {
        Request request = new Request.Builder()
                .url(url)
                .addHeader("Range", "bytes=" + downloadedBytes + "-")
                .build();

        Call call = client.newCall(request);
        activeHttpDownloads.put(existingFile.getName(), call);

        executorService.submit(() -> {
            try (Response response = call.execute()) {
                if (response.isSuccessful() || response.code() == 206) {
                    long contentLength = response.body().contentLength();
                    if (contentLength > 0) { // Ensure valid Content-Length
                        long expectedSize = contentLength + downloadedBytes;
                        saveFileWithProgress(response, existingFile, downloadedBytes,
                                new DownloadItem(existingFile.getName(), System.currentTimeMillis()), existingFile.getName());

                        // Verify total file size after resumption
                        long finalSize = existingFile.length();
                        if (finalSize < expectedSize) {
                            throw new IOException("Resumed download incomplete: expected " + expectedSize + " bytes but got " + finalSize);
                        }
                    }
                } else {
                    // If resumption fails, restart download without deleting the file first
                    downloadFile(url, "", "", "", existingFile.getName(), new DownloadItem(existingFile.getName(), System.currentTimeMillis()));
                }
            } catch (IOException e) {
                // Ensure clean retry only if the file is actually corrupted
                if (existingFile.exists() && existingFile.length() < downloadedBytes) {
                    existingFile.delete();
                }
                downloadFile(url, "", "", "", existingFile.getName(), new DownloadItem(existingFile.getName(), System.currentTimeMillis()));
            } finally {
                activeHttpDownloads.remove(existingFile.getName());
            }
        });
    }


    void startDownload(String videoUrl, String fileName, Context context) {
        // Ensure unique file name to avoid overwrites
        String uniqueFileName = ensureUniqueFileName(fileName);

        // Only handle normal HTTP downloads here
        HttpDownloaderBhub downloader = new HttpDownloaderBhub(context);
        downloader.downloadFile(videoUrl, "", "", "", uniqueFileName, new DownloadItem(uniqueFileName, System.currentTimeMillis()));
    }



    public void downloadFile(String url, String referer, String userAgent, String cookies, String fileName, DownloadItem downloadItem) {
        downloadFile(url, referer, userAgent, cookies, fileName, downloadItem, 0);
    }

    public void downloadFile(String url, String referer, String userAgent, String cookies, String fileName, DownloadItem downloadItem, long downloadedBytes) {
        // Check permissions for Android 9 and below
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            handler.post(() -> Toast.makeText(context, "No write permission. Cannot start download.", Toast.LENGTH_SHORT).show());
            return;
        }

        // Use public downloads directory for all Android versions
        File outputFile = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), ensureUniqueFileName(fileName));

        if (!outputFile.getParentFile().exists()) {
            outputFile.getParentFile().mkdirs();
        }

        Request.Builder requestBuilder = new Request.Builder()
                .url(url)
                .addHeader("Referer", referer)
                .addHeader("User-Agent", userAgent)
                .addHeader("Cookie", cookies);

        if (downloadedBytes > 0) {
            requestBuilder.addHeader("Range", "bytes=" + downloadedBytes + "-");
        }

        Request request = requestBuilder.build();
        Call call = client.newCall(request);
        activeHttpDownloads.put(fileName, call);
        cancelFlags.put(fileName, false);

        // Submit the download task to the ExecutorService
        Future<?> futureTask = executorService.submit(() -> {
            try (Response response = call.execute()) {
                if (response.isSuccessful() || response.code() == 206) {
                    saveFileWithProgress(response, outputFile, downloadedBytes, downloadItem, fileName);
                    if (!Boolean.TRUE.equals(cancelFlags.get(fileName))) {
                        showToast("Download complete: " + fileName);
                    }
                } else {
                    showToast("Failed to download: " + fileName);
                    downloadItem.setFailed(true);
                }
            } catch (IOException e) {
                if (Boolean.TRUE.equals(cancelFlags.get(fileName))) {
                    handler.post(() -> showToast("Download canceled: " + fileName));
                } else {
                    handler.post(() -> showToast("Download failed: " + e.getMessage()));
                }
                downloadItem.setFailed(true);
                cleanupPartialFiles(fileName, false);
            } finally {
                activeHttpDownloads.remove(fileName);
                downloadTasks.remove(fileName);
                cancelFlags.remove(fileName);
            }
        });

        downloadTasks.put(fileName, futureTask);
    }

    private void saveFileWithProgress(Response response, File outputFile, long downloadedBytes, DownloadItem downloadItem, String key) throws IOException {
        try (InputStream inputStream = response.body().byteStream();
             FileOutputStream outputStream = new FileOutputStream(outputFile, true)) { // Open in append mode

            byte[] buffer = new byte[4096];
            long totalBytes = response.body().contentLength() + downloadedBytes;
            long currentBytes = downloadedBytes;
            int bytesRead;

            while ((bytesRead = inputStream.read(buffer)) != -1) {
                if (Thread.currentThread().isInterrupted() || Boolean.TRUE.equals(cancelFlags.get(key))) {
                    throw new IOException("Download canceled.");
                }

                outputStream.write(buffer, 0, bytesRead);
                currentBytes += bytesRead;

                int progress = (int) ((currentBytes * 100) / totalBytes);
                downloadItem.setProgress(progress);
                handler.post(() -> updateDownloadProgressDialog(downloadItem));
            }
        } catch (IOException e) {
            cleanupPartialFiles(outputFile.getName(), false); // Remove incomplete file
            throw e; // Re-throw exception to notify the caller
        }
    }

    private void cleanupPartialFiles(String fileName, boolean allowResume) {
        // Use public downloads directory for all Android versions
        File outputFile = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), ensureUniqueFileName(fileName));

        if (outputFile.exists() && (!allowResume || !outputFile.canWrite())) {
            if (outputFile.delete()) {
                Log.d("FileCleanup", "Partial file deleted: " + fileName);
            } else {
                Log.d("FileCleanup", "Failed to delete partial file: " + fileName);
            }
        }
    }

    private void updateDownloadProgressDialog(DownloadItem downloadItem) {
        Log.d("DownloadProgress", "Progress: " + downloadItem.getProgress() + "% for " + downloadItem.getFileName());
    }

    private void showToast(String message) {
        handler.post(() -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show());
    }

    private String ensureUniqueFileName(String fileName) {
        File downloadDir;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        } else {
            downloadDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        }

        File outputFile = new File(downloadDir, fileName);

        String baseName = fileName.substring(0, fileName.lastIndexOf('.'));
        String extension = fileName.substring(fileName.lastIndexOf('.'));
        int count = 1;

        while (outputFile.exists()) {
            outputFile = new File(downloadDir, baseName + " (" + count + ")" + extension);
            count++;
        }
        return outputFile.getName();
    }
}

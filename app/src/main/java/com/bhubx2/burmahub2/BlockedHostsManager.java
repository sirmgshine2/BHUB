package com.bhubx2.burmahub2;

import android.net.Uri;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashSet;
import java.util.Set;

public class BlockedHostsManager {
    private static final String TAG = "BlockedHostsManager";
    private static final String BLOCKED_HOSTS_URL = "https://drive.google.com/uc?export=download&id=1xTyO0RDnaUeyxBgZjRBfIFiXTvrilaQr";
    private static final int MAX_LOAD_RETRY = 3;
    private Set<String> blockedHosts = new HashSet<>();

    public void loadBlockedHosts(final LoadBlockedHostsCallback callback) {
        new Thread(() -> {
            int loadRetryCount = 0;
            while (loadRetryCount < MAX_LOAD_RETRY) {
                try {
                    URL url = new URL(BLOCKED_HOSTS_URL);
                    HttpURLConnection urlConnection = (HttpURLConnection) url.openConnection();
                    InputStream inputStream = new BufferedInputStream(urlConnection.getInputStream());
                    blockedHosts = loadBlockedHostsFromStream(inputStream);
                    urlConnection.disconnect();
                    Log.d(TAG, "Blocked hosts loaded successfully.");
                    callback.onHostsLoaded(blockedHosts);
                    return; // Exit if successful
                } catch (IOException e) {
                    loadRetryCount++;
                    Log.e(TAG, "Error fetching blocked hosts, attempt: " + loadRetryCount, e);
                }
            }
            callback.onHostsLoadFailed(); // Notify of failure
        }).start();
    }

    private Set<String> loadBlockedHostsFromStream(InputStream inputStream) throws IOException {
        Set<String> blockedHosts = new HashSet<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String host = line.trim();
                if (!host.isEmpty()) {
                    blockedHosts.add(host);
                }
            }
        }
        Log.d(TAG, "Loaded Blocked Hosts: " + blockedHosts);
        return blockedHosts;
    }

    public boolean isBlocked(String url) {
        String host = Uri.parse(url).getHost();
        return host != null && (blockedHosts.contains(host) || blockedHosts.contains(getRootDomain(host)));
    }



    private String getRootDomain(String host) {
        String[] parts = host.split("\\.");
        if (parts.length > 2) {
            return parts[parts.length - 2] + "." + parts[parts.length - 1];
        }
        return host;
    }

    public interface LoadBlockedHostsCallback {
        void onHostsLoaded(Set<String> blockedHosts);
        void onHostsLoadFailed();
    }
}

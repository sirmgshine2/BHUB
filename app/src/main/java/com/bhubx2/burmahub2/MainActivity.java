package com.bhubx2.burmahub2;

import static android.content.ContentValues.TAG;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.app.ProgressDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Message;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.common.reflect.TypeToken;
import com.google.firebase.crashlytics.FirebaseCrashlytics;
import com.google.firebase.dynamiclinks.FirebaseDynamicLinks;
import com.google.gson.Gson;
import com.onesignal.OneSignal;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.lang.reflect.Type;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;



public class MainActivity extends AppCompatActivity {

    private WebView webView;
    public SwipeRefreshLayout swipeRefreshLayout;
    private DrawerLayout drawerLayout;
    private FloatingActionButton fab;
    private View offlineScreen;
    public ProgressDialog progressDialog;
    private NetworkChangeReceiver networkChangeReceiver;
    final List<String> capturedVideoLinks = new ArrayList<>();
    private final List<DownloadItem> ongoingDownloads = new ArrayList<>();
    private final List<String> capturedTsLinks = new ArrayList<>();
    private AlertDialog ongoingDownloadsDialog;
    private String blockedImageUrl;
    private WeakReference<AlertDialog> ongoingDownloadsDialogRef;
    private final Map<String, String> cachedResolutions = new ConcurrentHashMap<>();
    private final Map<String, String> cachedSizes = new ConcurrentHashMap<>();
    private final Map<String, String> cachedDurations = new ConcurrentHashMap<>();
    private Handler bannerHandler;
    private Runnable bannerRunnable;
    private boolean isBannerVisible = false;

    // Time constants
    private static final long BANNER_DISPLAY_DURATION = 59 * 1000; // 59 seconds
    private static final long BANNER_INTERVAL = 3 * 60 * 1000; // 3 minutes
    private boolean isUrlLoaded = false;
    private static final int STORAGE_PERMISSION_REQUEST_CODE = 100;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Call the update checker
        checkForUpdate();

        // Initialize DrawerLayout and fetch icons dynamically
        drawerLayout = findViewById(R.id.drawerLayout);
        fetchAndSetIcons();

        // Check and request storage permission for Android 9 and below
        checkAndRequestStoragePermission();

        //Button for download progress dialog
        ImageButton controlDownloadButton = findViewById(R.id.controlDownloadButton);
        controlDownloadButton.setOnClickListener(view -> {
            // Add click animation
            view.animate().scaleX(1.1f).scaleY(1.1f).setDuration(100).withEndAction(() ->
                    view.animate().scaleX(1.0f).scaleY(1.0f).setDuration(100)
            ).start();

            // Show the ongoing downloads dialog
            showOngoingDownloadsDialog();
        });


        // Button for capture download dialog
        ImageButton downloadButton = findViewById(R.id.downloadButton);
        downloadButton.setOnClickListener(view -> {
            // Add click animation
            view.animate().scaleX(1.1f).scaleY(1.1f).setDuration(100).withEndAction(() ->
                    view.animate().scaleX(1.0f).scaleY(1.0f).setDuration(100)
            ).start();

            // Check if video links are available
            if (capturedVideoLinks.isEmpty()) {
                Toast.makeText(this, "ခဏစောင့်ပါ(ကြာနေလျှင် Video ကိုဖွင့်ကြည့်ပါ)", Toast.LENGTH_SHORT).show();
            } else {
                // Show the download links dialog
                showDownloadLinksDialog();
            }
        });

        // Register the downloadReceiver for internal broadcasts
        IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);

        fetchBlockedImageUrl();

        // Register the receiver with appropriate flags based on API level
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) { // API 33+
            registerReceiver(downloadReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) { // API 26+
            registerReceiver(downloadReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(downloadReceiver, filter); // No flag required for API < 26
        }

        // Change as per user preference
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);


        findViewById(R.id.network_status_text_view);

        // Initialize views and components
        initUIComponents();

        // Set up SwipeRefreshLayout listener for reloading content
        setupSwipeRefresh();

        // Initialize onBackPressed callback
        setupOnBackPressedCallback();

        // Set up crash handlers and initialize Crashlytics
        setupCrashHandlers();

        // Initialize Firebase Crashlytics
        FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(true);

        // Initialize OneSignal
        OneSignal.initWithContext(this);
        OneSignal.setAppId("0770cf06-3f8b-470d-8afd-e1e15a74f7c6");

        // Set up WebView settings and configure the WebView
        setupWebView(blockedImageUrl);


        // Register the network change BroadcastReceiver
        registerNetworkReceiver();

        // Show offline screen if no internet is available
        if (!CheckNetwork.isInternetAvailable(this)) {
            WebView webView = findViewById(R.id.webView); // Replace with your WebView's ID
            webView.loadUrl("file:///android_asset/error_page.html");
        } else {
            handleDynamicLink(); // Handle dynamic links if available
        }

        loadOngoingDownloads();

        //Banner Upon the Container
        FrameLayout bottomAdBannerContainer = findViewById(R.id.bottomAdBannerContainer);
        ImageView bottomBannerImage = findViewById(R.id.bottomBannerImage);
        // Fetch banner data
        String jsonUrl = "https://drive.google.com/uc?export=download&id=17Lq2HqOgB5rEKtbJkLImH6S4CkTYqPHS";
        fetchBannerData(jsonUrl, new MultipleBannerCallback() {
            @Override
            public void onSuccess(List<BannerData> banners) {
                if (banners.size() > 2) { // Ensure at least 3 banners exist
                    BannerData thirdBanner = banners.get(2); // Use the third banner
                    Glide.with(MainActivity.this)
                            .load(thirdBanner.getImageUrl())
                            .diskCacheStrategy(DiskCacheStrategy.ALL) // Ensure caching
                            .into(bottomBannerImage);

                    bottomAdBannerContainer.setOnClickListener(v -> {
                        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(thirdBanner.getWebsiteUrl()));
                        startActivity(intent);
                    });

                    startBannerTimer(bottomAdBannerContainer); // Start the timer
                }
            }

            @Override
            public void onError() {
                Log.e("BottomBanner", "Failed to fetch or display the bottom banner.");
            }
        });
    }


    private void checkAndRequestStoragePermission() {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            // Request the permission
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    STORAGE_PERMISSION_REQUEST_CODE);
        }
    }

    boolean isNetworkAvailable() {
        ConnectivityManager connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            NetworkCapabilities capabilities = connectivityManager.getNetworkCapabilities(connectivityManager.getActiveNetwork());
            return capabilities != null &&
                    (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN));
        } else {
            NetworkInfo activeNetwork = connectivityManager.getActiveNetworkInfo();
            return activeNetwork != null && activeNetwork.isConnected();
        }
    }


    private void startBannerTimer(FrameLayout bottomAdBannerContainer) {
        bannerHandler = new Handler();
        bannerRunnable = new Runnable() {
            @Override
            public void run() {
                if (!isBannerVisible) {
                    // Show the banner
                    bottomAdBannerContainer.setVisibility(View.VISIBLE);
                    isBannerVisible = true;

                    // Hide the banner after 10 seconds
                    bannerHandler.postDelayed(() -> {
                        bottomAdBannerContainer.setVisibility(View.GONE);
                        isBannerVisible = false;

                        // Schedule the next display in 5 minutes
                        bannerHandler.postDelayed(bannerRunnable, BANNER_INTERVAL);
                    }, BANNER_DISPLAY_DURATION);
                }
            }
        };

        // Start the initial display
        bannerHandler.post(bannerRunnable);
    }


    private void fetchBlockedImageUrl() {
        String jsonUrl = "https://drive.google.com/uc?export=download&id=1J5h-dwS1NZ6xDpsieZqWulE21J-_qbaq"; // Replace with your JSON URL
        OkHttpClient client = new OkHttpClient();
        Request request = new Request.Builder().url(jsonUrl).build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                e.printStackTrace();
                Log.e(TAG, "Failed to fetch blocked image URL.");
                runOnUiThread(() -> setupWebView(null)); // Use fallback setup
            }

            @Override
            public void onResponse(Call call, Response response) {
                try {
                    if (response.isSuccessful()) {
                        String jsonData = response.body().string(); // Consume the response body

                        try {
                            JSONObject jsonObject = new JSONObject(jsonData);
                            JSONObject blockedContent = jsonObject.getJSONObject("blockedContent");
                            blockedImageUrl = blockedContent.getString("imageUrl");

                            runOnUiThread(() -> setupWebView(blockedImageUrl)); // Pass the fetched URL
                        } catch (JSONException e) {
                            e.printStackTrace();
                            Log.e(TAG, "Error parsing blocked image URL.");
                            runOnUiThread(() -> setupWebView(null)); // Use fallback setup
                        }
                    } else {
                        Log.e(TAG, "Error fetching JSON: " + response.message());
                        runOnUiThread(() -> setupWebView(null)); // Use fallback setup
                    }
                } catch (IOException e) {
                    e.printStackTrace();
                    Log.e(TAG, "Error reading response body.");
                    runOnUiThread(() -> setupWebView(null)); // Use fallback setup
                } finally {
                    response.close(); // Ensure the response is closed
                }
            }
        });
    }




    private void setupWebView(String blockedImageUrl) {
        if (isUrlLoaded) return;

        webView = findViewById(R.id.webView);
        WebSettings webSettings = webView.getSettings();

        // Configure WebView settings
        webSettings.setJavaScriptEnabled(true);
        webSettings.setDomStorageEnabled(true);
        webSettings.setAllowFileAccess(true);
        webSettings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        webSettings.setCacheMode(WebSettings.LOAD_DEFAULT);
        webSettings.setUseWideViewPort(true);
        webSettings.setUserAgentString("Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/118.0.5993.65 Mobile Safari/537.36");

        webView.setOverScrollMode(WebView.OVER_SCROLL_NEVER);
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        // Set WebView Client and Chrome Client
        webView.setWebViewClient(new WebViewClient(this, blockedImageUrl));
        webView.setWebChromeClient(new MyWebChromeClient(fab));

        // Load initial URL
        webView.loadUrl("https://www.burmahub.eu.org");
        isUrlLoaded = true;
    }


    private void fetchAndSetIcons() {
        String jsonUrl = "https://drive.google.com/uc?export=download&id=1u9Sf5-YDv2ns2_0tS7bUH5LPpTcbmZPg"; // Drawer Icons URL
        SharedPreferences preferences = getSharedPreferences("AppPrefs", MODE_PRIVATE);
        String lastJsonHash = preferences.getString("iconsHash", ""); // Previously cached JSON hash

        OkHttpClient client = new OkHttpClient();
        Request request = new Request.Builder()
                .url(jsonUrl)
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                e.printStackTrace();
                Log.e("FetchAndSetIcons", "Failed to fetch icons: " + e.getMessage());
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "Failed to fetch icons", Toast.LENGTH_SHORT).show();
                    setIconsFromCache(); // Use cached icons if fetch fails
                });
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                try {
                    String jsonData = null;

                    // Read the response body once and store it in jsonData
                    if (response.isSuccessful() && response.body() != null) {
                        jsonData = response.body().string();
                    }

                    if (jsonData != null) {
                        String currentJsonHash = md5Hash(jsonData); // Hash the JSON to detect changes

                        // Check if the JSON has changed
                        if (lastJsonHash.equals(currentJsonHash)) {
                            Log.d("Cache", "No changes in icon JSON, using cached icons.");
                            runOnUiThread(MainActivity.this::setIconsFromCache); // Use cached icons
                            return;
                        }

                        // Parse and cache new icons if JSON has changed
                        JSONObject jsonResponse = new JSONObject(jsonData);
                        JSONObject iconsObject = jsonResponse.getJSONObject("icons");
                        Map<String, IconData> icons = new HashMap<>();

                        for (int i = 1; i <= 100; i++) { // Assuming a maximum of 100 icons
                            String iconKey = "link_icon" + i;
                            if (iconsObject.has(iconKey)) {
                                JSONObject icon = iconsObject.getJSONObject(iconKey);
                                String imageUrl = icon.getString("imageUrl");
                                String webUrl = icon.getString("webUrl");
                                String packageName = icon.optString("packageName", null);

                                icons.put(iconKey, new IconData(imageUrl, webUrl, packageName));
                            }
                        }

                        // Save icons and hash to cache
                        saveIconsToCache(icons);
                        preferences.edit().putString("iconsHash", currentJsonHash).apply();

                        // Update UI with new icons
                        runOnUiThread(MainActivity.this::setIconsFromCache);
                    }
                } catch (JSONException e) {
                    e.printStackTrace();
                    Log.e("FetchAndSetIcons", "JSON Parsing error: " + e.getMessage());
                } finally {
                    response.close();
                }
            }
        });
    }

    private void saveIconsToCache(Map<String, IconData> icons) {
        SharedPreferences preferences = getSharedPreferences("AppPrefs", MODE_PRIVATE);
        Gson gson = new Gson();
        preferences.edit().putString("cachedIcons", gson.toJson(icons)).apply();
    }

    private void setIconsFromCache() {
        SharedPreferences preferences = getSharedPreferences("AppPrefs", MODE_PRIVATE);
        String json = preferences.getString("cachedIcons", "");
        if (!json.isEmpty()) {
            Map<String, IconData> icons = new Gson().fromJson(json, new TypeToken<Map<String, IconData>>() {}.getType());
            for (Map.Entry<String, IconData> entry : icons.entrySet()) {
                String iconKey = entry.getKey();
                IconData iconData = entry.getValue();

                int viewId = getResources().getIdentifier(iconKey, "id", getPackageName());
                if (viewId != 0) {
                    View iconView = findViewById(viewId);

                    if (iconView instanceof ImageView) {
                        Glide.with(this)
                                .load(iconData.getImageUrl())
                                .diskCacheStrategy(DiskCacheStrategy.ALL) // Ensure images are cached
                                .into((ImageView) iconView);

                        // Make sure the view is clickable
                        iconView.setClickable(true);

                        iconView.setOnClickListener(v -> {
                            Log.d("IconClick", "Icon clicked: " + iconKey);

                            // Start the animation
                            v.animate()
                                    .scaleX(1.1f)
                                    .scaleY(1.1f)
                                    .setDuration(200)
                                    .withEndAction(() -> {
                                        v.animate()
                                                .scaleX(1.0f)
                                                .scaleY(1.0f)
                                                .setDuration(200)
                                                .withEndAction(() -> {
                                                    // Close the drawer after the animation completes
                                                    DrawerLayout drawerLayout = findViewById(R.id.drawerLayout);

                                                    drawerLayout.closeDrawer(GravityCompat.START);

                                                    // Perform the navigation or other actions
                                                    if (iconData.getPackageName() != null) {
                                                        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(iconData.getWebUrl()));
                                                        intent.setPackage(iconData.getPackageName());
                                                        if (intent.resolveActivity(getPackageManager()) != null) {
                                                            startActivity(intent);
                                                        } else {
                                                            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(iconData.getWebUrl())));
                                                        }
                                                    } else {
                                                        openUrlInWebView(iconData.getWebUrl());
                                                    }
                                                })
                                                .start();
                                    })
                                    .start();
                        });
                    }
                }
            }
        }
    }





    private void showDownloadLinksDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.captured_links_dialog, null);
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setView(dialogView);

        final AlertDialog alertDialog = builder.create();

        RecyclerView recyclerView = dialogView.findViewById(R.id.downloadLinksRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.addItemDecoration(new SpaceItemDecoration(16)); // 16dp spacing

        // Add spacing between items
        int spacing = getResources().getDimensionPixelSize(R.dimen.recycler_view_spacing);
        recyclerView.addItemDecoration(new SpaceItemDecoration(spacing));

        DownloadLinksAdapter adapter = getDownloadLinksAdapter(alertDialog);

        recyclerView.setAdapter(adapter);

        Button closeButton = dialogView.findViewById(R.id.closeButton);
        closeButton.setOnClickListener(v -> alertDialog.dismiss());

        // Banner integration
        FrameLayout adBannerContainer = dialogView.findViewById(R.id.adBannerContainer);
        ImageView bannerImage = dialogView.findViewById(R.id.bannerImage);

        // Fetch banner data
        String jsonUrl = "https://drive.google.com/uc?export=download&id=17Lq2HqOgB5rEKtbJkLImH6S4CkTYqPHS"; // Replace with actual JSON URL
        fetchBannerData(jsonUrl, new MultipleBannerCallback() {
            @Override
            public void onSuccess(List<BannerData> banners) {
                if (!banners.isEmpty()) {
                    BannerData bannerData = banners.get(0); // Use the first banner
                    Glide.with(dialogView.getContext())
                            .load(bannerData.getImageUrl())
                            .diskCacheStrategy(DiskCacheStrategy.ALL) // Ensure caching
                            .into(bannerImage);

                    adBannerContainer.setOnClickListener(v -> {
                        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(bannerData.getWebsiteUrl()));
                        startActivity(intent);
                    });
                }
            }

            @Override
            public void onError() {
                adBannerContainer.setVisibility(View.GONE);
            }
        });


        // Automatically refresh the dialog as metadata is fetched
        startDialogMetadataUpdater(adapter);

        alertDialog.setOnDismissListener(dialog -> {
            // Stop all handlers when dialog is dismissed
            Handler handler = new Handler();
            handler.removeCallbacksAndMessages(null);
        });

        alertDialog.show();

    }


    private void fetchBannerData(String jsonUrl, MultipleBannerCallback callback) {
        SharedPreferences preferences = getSharedPreferences("AppPrefs", MODE_PRIVATE);
        String lastJsonHash = preferences.getString("bannersHash", ""); // Previously cached JSON hash

        // Check if cached banners exist
        List<BannerData> cachedBanners = getCachedBanners();
        if (!cachedBanners.isEmpty()) {
            Log.d("Cache", "Using cached banners immediately.");
            callback.onSuccess(cachedBanners); // Use cached banners immediately
        }

        // Proceed to fetch new data
        OkHttpClient client = new OkHttpClient();
        Request request = new Request.Builder().url(jsonUrl).build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                e.printStackTrace();
                runOnUiThread(callback::onError); // Use cached data on error
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful() && response.body() != null) {
                    try {
                        String jsonData = response.body().string();
                        String currentJsonHash = md5Hash(jsonData);

                        // Check if JSON hash matches
                        if (lastJsonHash.equals(currentJsonHash)) {
                            Log.d("Cache", "No changes in banner JSON. Using cached data.");
                            return; // No need to update cache
                        }

                        // Parse and update cache
                        JSONObject jsonObject = new JSONObject(jsonData);
                        List<BannerData> banners = new ArrayList<>();
                        for (int i = 0; i < jsonObject.getJSONArray("banners").length(); i++) {
                            JSONObject bannerObject = jsonObject.getJSONArray("banners").getJSONObject(i);
                            String imageUrl = bannerObject.getString("imageUrl");
                            String websiteUrl = bannerObject.getString("websiteUrl");
                            banners.add(new BannerData(imageUrl, websiteUrl));
                        }

                        saveBannersToCache(banners);
                        preferences.edit().putString("bannersHash", currentJsonHash).apply();

                        runOnUiThread(() -> callback.onSuccess(banners));
                    } catch (JSONException e) {
                        e.printStackTrace();
                        runOnUiThread(callback::onError);
                    }
                } else {
                    runOnUiThread(callback::onError);
                }
            }
        });
    }



    // Helper to generate MD5 hash
    private String md5Hash(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(input.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            e.printStackTrace();
            return "";
        }
    }




    // Helper to save banners to cache
    private void saveBannersToCache(List<BannerData> banners) {
        SharedPreferences preferences = getSharedPreferences("AppPrefs", MODE_PRIVATE);
        Gson gson = new Gson();
        preferences.edit().putString("cachedBanners", gson.toJson(banners)).apply();
    }


    // Helper to get cached banners
    private List<BannerData> getCachedBanners() {
        SharedPreferences preferences = getSharedPreferences("AppPrefs", MODE_PRIVATE);
        String json = preferences.getString("cachedBanners", "");
        if (!json.isEmpty()) {
            return new Gson().fromJson(json, new TypeToken<List<BannerData>>() {}.getType());
        }
        return new ArrayList<>();
    }



    interface MultipleBannerCallback {
        void onSuccess(List<BannerData> banners);
        void onError();
    }

    static class BannerData {
        private final String imageUrl;
        private final String websiteUrl;

        public BannerData(String imageUrl, String websiteUrl) {
            this.imageUrl = imageUrl;
            this.websiteUrl = websiteUrl;
        }

        public String getImageUrl() {
            return imageUrl;
        }

        public String getWebsiteUrl() {
            return websiteUrl;
        }
    }




    private void startDialogMetadataUpdater(DownloadLinksAdapter adapter) {
        Handler handler = new Handler();
        Runnable updateTask = new Runnable() {
            @Override
            public void run() {
                // Ensure adapter updates are triggered if the dialog is still visible
                if (adapter != null) {
                    adapter.notifyDataSetChanged();
                }
                handler.postDelayed(this, 700); // Update every 0.5 second
            }
        };
        handler.post(updateTask);
    }


    @NonNull
    private DownloadLinksAdapter getDownloadLinksAdapter(AlertDialog alertDialog) {
        // Pass the original list directly to the adapter
        return new DownloadLinksAdapter(this, capturedVideoLinks, videoLabel -> {
            int index = capturedVideoLinks.indexOf(videoLabel);
            if (index != -1) {
                String originalUrl = capturedVideoLinks.get(index);

                // Close the DownloadLinksDialog
                alertDialog.dismiss();

                // Show the metadata dialog instead of starting download
                showMetadataDialog(originalUrl);
            }
        });
    }



    private void showMetadataDialog(String videoUrl) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.metadata_dialog, null);
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setView(dialogView);

        AlertDialog metadataDialog = builder.create();

        // Initialize UI components in the dialog
        TextView videoNameText = dialogView.findViewById(R.id.videoName);
        TextView resolutionText = dialogView.findViewById(R.id.resolution);
        TextView sizeText = dialogView.findViewById(R.id.size);
        TextView durationText = dialogView.findViewById(R.id.duration);
        Button startDownloadButton = dialogView.findViewById(R.id.startDownloadButton);

        // Set video metadata (get title from WebView URL)
        String videoName = getPageTitle(webView.getUrl());
        videoNameText.setText(videoName != null ? videoName + ".mp4" : "Unknown Video.mp4");

        // Set initial loading text
        resolutionText.setText("Resolution: Loading...");
        sizeText.setText("Size: Loading...");
        durationText.setText("Duration: Loading...");

        // Fetch video size, resolution, and duration asynchronously if missing
        if (!cachedResolutions.containsKey(videoUrl)) {
            fetchVideoResolution(videoUrl, resolutionText);
        } else {
            resolutionText.setText(cachedResolutions.get(videoUrl));
        }

        if (!cachedSizes.containsKey(videoUrl)) {
            fetchVideoSize(videoUrl, sizeText);
        } else {
            sizeText.setText(cachedSizes.get(videoUrl));
        }

        if (!cachedDurations.containsKey(videoUrl)) {
            fetchVideoDuration(videoUrl, durationText);
        } else {
            durationText.setText(cachedDurations.get(videoUrl));
        }

        // Handle Start Download button click
        startDownloadButton.setOnClickListener(v -> {
            metadataDialog.dismiss(); // Close metadata dialog
            startDownload(videoUrl);
        });

        // Fetch metadata in parallel
        fetchMetadata(videoUrl, resolutionText, sizeText, durationText);

        metadataDialog.show();
    }



    private final ExecutorService executorService = Executors.newFixedThreadPool(3);

    private void fetchMetadata(String videoUrl, TextView resolutionTextView, TextView sizeTextView, TextView durationTextView) {
        CountDownLatch latch = new CountDownLatch(3);

        executorService.submit(() -> {
            try {
                fetchVideoResolution(videoUrl, resolutionTextView);
            } finally {
                latch.countDown();
            }
        });

        executorService.submit(() -> {
            try {
                fetchVideoSize(videoUrl, sizeTextView);
            } finally {
                latch.countDown();
            }
        });

        executorService.submit(() -> {
            try {
                fetchVideoDuration(videoUrl, durationTextView);
            } finally {
                latch.countDown();
            }
        });

        new Thread(() -> {
            try {
                latch.await();
                Log.d("FetchMetadata", "All metadata fetched successfully.");
            } catch (InterruptedException e) {
                Log.e("FetchMetadata", "Fetching interrupted: " + e.getMessage());
            }
        }).start();
    }





    // Max Retry Count & Persistent Failed Download Queue
    private static final int MAX_RETRY_COUNT = 3;
    private final Map<String, Integer> retryCounts = new ConcurrentHashMap<>();
    private final List<String> failedDownloads = new ArrayList<>();

    private void startDownloadWithRetry(String videoUrl) {
        if (!isNetworkAvailable()) {
            Toast.makeText(this, "No internet connection. Retry later.", Toast.LENGTH_SHORT).show();
            failedDownloads.add(videoUrl);
            return;
        }

        int retryCount = retryCounts.containsKey(videoUrl) ? retryCounts.get(videoUrl) : 0;
        if (retryCount >= MAX_RETRY_COUNT) {
            Toast.makeText(this, "Max retries reached for " + videoUrl, Toast.LENGTH_SHORT).show();
            failedDownloads.add(videoUrl);
            return;
        }
        retryCounts.put(videoUrl, retryCount + 1);


        new Handler().postDelayed(() -> {
            startDownload(videoUrl);
        }, 3000); // 3 seconds delay before retry
    }

    private void retryFailedDownloads() {
        if (!isNetworkAvailable()) {
            Toast.makeText(this, "No internet. Retrying later.", Toast.LENGTH_SHORT).show();
            return;
        }

        List<String> toRetry = new ArrayList<>(failedDownloads);
        failedDownloads.clear();

        for (String url : toRetry) {
            startDownloadWithRetry(url);
        }
    }

    private void startDownload(String videoUrl) {
        String linkType = detectLinkType(videoUrl);

        switch (linkType) {
            case "M3U8":
                downloadM3u8WithFFmpeg(videoUrl, "output.mp4");
                showOngoingDownloadsDialog();
                break;
            case "TS":
                fetchAndDownloadTs(videoUrl, "output.mp4");
                break;
            case "DASH":
                fetchMpdContent(videoUrl, "output.mp4");
                break;
            case "DIRECT":
                downloadDirectVideo(videoUrl);
                break;
            case "CUSTOM":
                downloadCustomLinks(videoUrl);
                break;
            default:
                Toast.makeText(this, "Unsupported link type: " + videoUrl, Toast.LENGTH_SHORT).show();
        }
    }



    private void fetchVideoResolution(String videoUrl, TextView resolutionTextView) {
        if (cachedResolutions.containsKey(videoUrl)) {
            resolutionTextView.setText("Resolution: " + cachedResolutions.get(videoUrl));
            return;
        }

        // FFmpeg Command for Resolution
        String ffmpegCommand = "-i \"" + videoUrl + "\"";
        FFmpegKit.executeAsync(ffmpegCommand, session -> {
            String logs = session.getOutput();
            String resolution = parseResolutionFromLogs(logs);

            if (resolution != null) {
                cachedResolutions.put(videoUrl, resolution);
                runOnUiThread(() -> resolutionTextView.setText("Resolution: " + resolution));
            } else {
                runOnUiThread(() -> resolutionTextView.setText("Resolution: Unknown"));
            }
        });
    }

    // Parse resolution from FFmpeg logs
    private String parseResolutionFromLogs(String logs) {
        try {
            // Regex to extract resolution (e.g., 1920x1080)
            Pattern resolutionPattern = Pattern.compile("Stream #.*?Video:.*?(\\d{2,5})x(\\d{2,5})");
            Matcher matcher = resolutionPattern.matcher(logs);

            if (matcher.find()) {
                return matcher.group(1) + "x" + matcher.group(2); // Return resolution in "1920x1080" format
            }
        } catch (Exception e) {
            Log.e("ResolutionParsing", "Error parsing resolution: " + e.getMessage());
        }
        return null;
    }



    private void fetchVideoSize(String videoUrl, TextView sizeTextView) {
        if (cachedSizes.containsKey(videoUrl)) {
            sizeTextView.setText("Size: " + cachedSizes.get(videoUrl)); // Return cached size
            return;
        }

        if (videoUrl.contains(".m3u8")) {
            fetchEstimatedM3u8Size(videoUrl, sizeTextView); // Handle M3U8 size estimation
        } else {
            fetchDirectOrHttpSize(videoUrl, sizeTextView); // Handle Direct and HTTP links
        }
    }


    private void fetchDirectOrHttpSize(String videoUrl, TextView sizeTextView) {
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .build();

        // First try HEAD request
        Request headRequest = new Request.Builder()
                .url(videoUrl)
                .head()
                .build();

        client.newCall(headRequest).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                fetchFileSizeWithPartialGet(videoUrl, sizeTextView); // Fallback to partial GET
            }

            @Override
            public void onResponse(Call call, Response response) {
                try {
                    if (response.isSuccessful()) {
                        long sizeInBytes = response.body().contentLength();
                        if (sizeInBytes > 0) {
                            String size = formatFileSize(sizeInBytes);
                            cachedSizes.put(videoUrl, size);
                            runOnUiThread(() -> sizeTextView.setText("Size: " + size));
                        } else {
                            fetchFileSizeWithPartialGet(videoUrl, sizeTextView); // Fallback if size is invalid
                        }
                    } else {
                        fetchFileSizeWithPartialGet(videoUrl, sizeTextView);
                    }
                } finally {
                    response.close(); // Ensure the response is closed
                }
            }
        });
    }


    private void fetchFileSizeWithPartialGet(String videoUrl, TextView sizeTextView) {
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .build();

        Request partialGetRequest = new Request.Builder()
                .url(videoUrl)
                .addHeader("Range", "bytes=0-1024") // Fetch the first 1 KB
                .build();

        client.newCall(partialGetRequest).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> sizeTextView.setText("Size: Unknown"));
            }

            @Override
            public void onResponse(Call call, Response response) {
                try {
                    if (response.isSuccessful()) {
                        String contentRange = response.header("Content-Range");
                        if (contentRange != null) {
                            long sizeInBytes = parseSizeFromContentRange(contentRange);
                            if (sizeInBytes > 0) {
                                String size = formatFileSize(sizeInBytes);
                                cachedSizes.put(videoUrl, size);
                                runOnUiThread(() -> sizeTextView.setText("Size: " + size));
                            }
                        } else {
                            runOnUiThread(() -> sizeTextView.setText("Size: Unknown"));
                        }
                    }
                } finally {
                    response.close(); // Ensure the response is closed
                }
            }
        });
    }


    private void fetchEstimatedM3u8Size(String m3u8Url, TextView sizeTextView) {
        OkHttpClient client = new OkHttpClient();

        Request request = new Request.Builder()
                .url(m3u8Url)
                .header("User-Agent", "Mozilla/5.0")
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e("M3U8Size", "Failed to fetch M3U8 file: " + e.getMessage());
                runOnUiThread(() -> sizeTextView.setText("Size: Unknown"));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                try {
                    if (response.isSuccessful()) {
                        String m3u8Content = response.body().string();
                        List<String> tsUrls = parseM3u8ForTsLinks(m3u8Content, m3u8Url);

                        if (tsUrls.isEmpty()) {
                            runOnUiThread(() -> sizeTextView.setText("Size: Unknown"));
                            return;
                        }

                        estimateTotalM3u8Size(tsUrls, sizeTextView);
                    }
                } finally {
                    response.close(); // Ensure the response is closed
                }
            }
        });
    }

    private void estimateTotalM3u8Size(List<String> tsUrls, TextView sizeTextView) {
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .build();

        final long[] totalSize = {0};
        final int[] checkedSegments = {0};
        int sampleSize = Math.min(5, tsUrls.size()); // Check the first 5 TS segments

        for (int i = 0; i < sampleSize; i++) {
            String tsUrl = tsUrls.get(i);

            Request request = new Request.Builder()
                    .url(tsUrl)
                    .header("Range", "bytes=0-1024") // Partial GET request: first 1 KB
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    Log.e("TSSize", "Failed to fetch TS segment size: " + e.getMessage());
                    decrementAndCheckCompletion();
                }

                @Override
                public void onResponse(Call call, Response response) {
                    if (response.isSuccessful()) {
                        String contentRange = response.header("Content-Range");
                        if (contentRange != null) {
                            long segmentSize = parseSizeFromContentRange(contentRange);
                            if (segmentSize > 0) {
                                synchronized (totalSize) {
                                    totalSize[0] += segmentSize;
                                }
                            }
                        }
                    }
                    decrementAndCheckCompletion();
                }

                private void decrementAndCheckCompletion() {
                    checkedSegments[0]++;
                    if (checkedSegments[0] == sampleSize) {
                        // Estimate total size based on average segment size
                        long averageSize = totalSize[0] / Math.max(1, checkedSegments[0]);
                        long estimatedTotalSize = averageSize * tsUrls.size();
                        String sizeFormatted = formatFileSize(estimatedTotalSize);

                        runOnUiThread(() -> sizeTextView.setText("Size: ~" + sizeFormatted));
                    }
                }
            });
        }
    }

    private long parseSizeFromContentRange(String contentRange) {
        try {
            String[] parts = contentRange.split("/");
            if (parts.length > 1) {
                return Long.parseLong(parts[1]); // Extract total size from Content-Range
            }
        } catch (Exception e) {
            Log.e("ContentRangeParse", "Failed to parse Content-Range: " + e.getMessage());
        }
        return -1;
    }

    private List<String> parseM3u8ForTsLinks(String m3u8Content, String baseUrl) {
        List<String> tsUrls = new ArrayList<>();
        String basePath = baseUrl.substring(0, baseUrl.lastIndexOf('/') + 1);

        for (String line : m3u8Content.split("\n")) {
            if (!line.startsWith("#") && line.trim().length() > 0) {
                // Construct absolute URL for TS files
                String tsUrl = line.startsWith("http") ? line : basePath + line;
                tsUrls.add(tsUrl);
            }
        }
        return tsUrls;
    }

    private String formatFileSize(long sizeInBytes) {
        double sizeInMB = sizeInBytes / (1024.0 * 1024.0);
        return String.format(Locale.US, "%.2f MB", sizeInMB);
    }





    private void fetchVideoDuration(String videoUrl, TextView durationTextView) {
        if (cachedDurations.containsKey(videoUrl)) {
            durationTextView.setText("Duration: " + cachedDurations.get(videoUrl)); // Return cached duration
            return;
        }

        String ffmpegCommand = "-i \"" + videoUrl + "\"";
        FFmpegKit.executeAsync(ffmpegCommand, session -> {
            String logs = session.getOutput();
            float duration = parseDurationFromLogs(logs);

            if (duration > 0) {
                String formattedDuration = formatDuration(duration);
                cachedDurations.put(videoUrl, formattedDuration); // Cache the result
                runOnUiThread(() -> durationTextView.setText("Duration: " + formattedDuration));
            } else {
                runOnUiThread(() -> durationTextView.setText("Duration: Unknown"));
            }
        });
    }


    private String formatDuration(float totalSeconds) {
        int hours = (int) (totalSeconds / 3600);
        int minutes = (int) ((totalSeconds % 3600) / 60);
        int seconds = (int) (totalSeconds % 60);
        return String.format(Locale.US, "%dh %dmin %dsec", hours, minutes, seconds);
    }


    String detectLinkType(String url) {
        if (url.contains(".m3u8")) {
            return "M3U8"; // HLS playlist
        } else if (url.contains(".ts")) {
            return "TS"; // HLS segment
        } else if (url.contains(".mpd")) {
            return "DASH"; // DASH playlist
        } else if (url.endsWith(".mp4") && (url.contains("init-") || url.contains("index-"))) {
            return "DASH_INIT"; // DASH initialization or index file
        } else if (url.endsWith(".mp4") || url.endsWith(".mkv") || url.endsWith(".3gp") || url.endsWith(".webm")) {
            return "DIRECT"; // Direct video file
        } else if (url.matches(".*\\.(mp4|mkv|3gp|webm)(\\?.*)?$")) {
            return "DIRECT"; // Direct video file
        } else if (url.contains("get_file") && url.contains("download_filename") && url.contains("download=true")) {
            return "CUSTOM"; // Direct video file with query parameters for download
        } else {
            return "UNKNOWN"; // Unsupported type
        }
    }



    private void downloadCustomLinks(String videoUrl) {
        String referer = webView.getUrl(); // Get the referer
        String userAgent = webView.getSettings().getUserAgentString(); // Get User-Agent
        String cookies = CookieManager.getInstance().getCookie(videoUrl); // Get cookies

        // Generate file name based on page title or URL
        String pageTitle = webView.getTitle(); // Fetch the webpage title
        String fileName = pageTitle != null && !pageTitle.isEmpty()
                ? sanitizeFileName(pageTitle) + ".mp4" // Use page title (non-English friendly)
                : extractFileNameFromUrl(videoUrl);    // Fallback to URL-based name

        // Create a new DownloadItem for progress tracking
        DownloadItem downloadItem = new DownloadItem(fileName, System.currentTimeMillis());

        // Add this item to the list of ongoing downloads (assuming you have a list)
        ongoingDownloads.add(downloadItem);
        updateDownloadProgressDialog(); // Update UI if needed

        // Show the progress dialog immediately
        showOngoingDownloadsDialog();

        // Use the HttpDownloaderBhub to download the file and track progress
        HttpDownloaderBhub downloader = new HttpDownloaderBhub(this);
        downloader.downloadFile(videoUrl, referer, userAgent, cookies, fileName, downloadItem);
    }



    private void fetchMpdContent(String mpdUrl, String outputFileName) {
        new Thread(() -> {
            try {
                OkHttpClient client = new OkHttpClient();
                Request request = new Request.Builder()
                        .url(mpdUrl)
                        .header("User-Agent", "Mozilla/5.0")
                        .build();

                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        String mpdContent = response.body().string();
                        List<String> segmentUrls = parseMpdContent(mpdContent, mpdUrl);

                        // Download and merge segments
                        downloadAndMergeTs(segmentUrls, outputFileName);
                    } else {
                        Log.e("MPD", "Failed to fetch MPD file: " + response.message());
                    }
                }
            } catch (Exception e) {
                Log.e("MPD", "Error processing MPD: " + e.getMessage());
            }
        }).start();
    }


    private List<String> parseMpdContent(String mpdContent, String baseUrl) {
        List<String> segmentUrls = new ArrayList<>();
        String basePath = baseUrl.substring(0, baseUrl.lastIndexOf('/') + 1);

        // Parse MPD for segment URLs
        Pattern pattern = Pattern.compile("media=\"(.+?)\"");
        Matcher matcher = pattern.matcher(mpdContent);
        while (matcher.find()) {
            String relativeUrl = matcher.group(1);
            segmentUrls.add(basePath + relativeUrl);
        }

        return segmentUrls;
    }


    private void requestWritePermission() {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) { // For Android 9 and below
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 100);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == STORAGE_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Storage permission granted.", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Storage permission is required to download files.", Toast.LENGTH_SHORT).show();
            }
        }
    }



    private void downloadDirectVideo(String videoUrl) {
        // Check permissions for Android 9 and below
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "No write permission. Cannot start download.", Toast.LENGTH_SHORT).show();
            requestWritePermission();
            return;
        }

        try {
            // Generate file name based on the page title or fallback to the URL's last segment
            String pageTitle = webView != null ? webView.getTitle() : null;
            String fileName = pageTitle != null && !pageTitle.isEmpty()
                    ? sanitizeFileName(pageTitle) + ".mp4"
                    : videoUrl.substring(videoUrl.lastIndexOf('/') + 1).split("\\?")[0];

            // Use public downloads directory for all Android versions
            File downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (!downloadDir.exists()) {
                downloadDir.mkdirs();
            }

            // Ensure unique file name to avoid overwrites
            File outputFile = new File(downloadDir, ensureUniqueFileName(fileName));

            // Configure the DownloadManager request
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(videoUrl));
            request.setTitle("Downloading Video");
            request.setDescription("Downloading " + fileName);
            request.setDestinationUri(Uri.fromFile(outputFile));
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.addRequestHeader("User-Agent", "Mozilla/5.0");
            request.addRequestHeader("Accept", "video/*");

            // Start the download
            DownloadManager downloadManager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            if (downloadManager != null) {
                downloadManager.enqueue(request);
                Toast.makeText(this, "Download started: " + fileName, Toast.LENGTH_SHORT).show();
            } else {
                throw new IllegalStateException("Download Manager not available");
            }
        } catch (Exception e) {
            Log.e("DownloadError", "Error downloading file: " + e.getMessage());
            Toast.makeText(this, "Error: Unable to download the file.", Toast.LENGTH_SHORT).show();
        }
    }



    private void showOngoingDownloadsDialog() {
        if (isFinishing() || isDestroyed()) {
            return; // Prevent showing the dialog if the activity is finishing
        }

        // Inflate the custom dialog view
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_downloads, null);

        // Set up the dialog builder
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setView(dialogView);

        // Add a title to the dialog
        TextView dialogTitle = dialogView.findViewById(R.id.dialogTitle);
        dialogTitle.setText("Ongoing Downloads"); // Set the title text

        RecyclerView recyclerView = dialogView.findViewById(R.id.downloadsRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        // Adapter setup
        OngoingDownloadsAdapter adapter = new OngoingDownloadsAdapter(this, ongoingDownloads, (item, action) -> {
            switch (action) {

                case "pause":
                    // Pause logic (if required)
                    break;

                case "resume":
                    togglePauseDownload(item.getDownloadId());
                    break;

                case "retry":
                    handleRetryAction(item);
                    break;

                case "cancel":
                    if (isFFmpegDownload(item)) {
                        cancelFFmpegDownload(item.getFileName());
                    } else {
                        cancelHttpDownload(item.getFileName());
                    }
                    ongoingDownloads.remove(item); // Remove canceled item from the list
                    break;
            }
        });
        recyclerView.setAdapter(adapter);

        // Add a close button to the dialog
        Button closeButton = dialogView.findViewById(R.id.closeButton);
        closeButton.setText("Close");
        closeButton.setOnClickListener(v -> {
            if (ongoingDownloadsDialogRef != null) {
                AlertDialog dialog = ongoingDownloadsDialogRef.get();
                if (dialog != null) {
                    dialog.dismiss(); // Dismiss the dialog
                }
            }
        });

        // Create the dialog and set the WeakReference
        AlertDialog dialog = builder.create();
        ongoingDownloadsDialogRef = new WeakReference<>(dialog);

        dialog.setOnDismissListener(dialogInterface -> ongoingDownloadsDialogRef = null);

        // Load Banner Data from JSON URL
        String jsonUrl = "https://drive.google.com/uc?export=download&id=17Lq2HqOgB5rEKtbJkLImH6S4CkTYqPHS"; // Replace with your actual JSON URL
        FrameLayout adBannerContainer = dialogView.findViewById(R.id.adBannerContainer);
        ImageView bannerImage = dialogView.findViewById(R.id.bannerImage);

        fetchBannerData(jsonUrl, new MultipleBannerCallback() {
            @Override
            public void onSuccess(List<BannerData> banners) {
                if (!banners.isEmpty()) {
                    BannerData bannerData = banners.get(1); // Use the second banner
                    Glide.with(dialogView.getContext())
                            .load(bannerData.getImageUrl())
                            .diskCacheStrategy(DiskCacheStrategy.ALL) // Ensure caching
                            .into(bannerImage);

                    adBannerContainer.setOnClickListener(v -> {
                        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(bannerData.getWebsiteUrl()));
                        startActivity(intent);
                    });
                }
            }

            @Override
            public void onError() {
                adBannerContainer.setVisibility(View.GONE);
            }
        });



        dialog.show();

        // Start updating the progress dialog periodically
        startProgressUpdater(adapter);
    }




    private void startProgressUpdater(OngoingDownloadsAdapter adapter) {
        Handler handler = new Handler();
        Runnable progressUpdateTask = new Runnable() {
            @Override
            public void run() {
                if (ongoingDownloadsDialogRef != null) {
                    AlertDialog dialog = ongoingDownloadsDialogRef.get();
                    if (dialog != null && dialog.isShowing()) {
                        // Notify the adapter to refresh progress
                        adapter.notifyDataSetChanged();
                        handler.postDelayed(this, 1000); // Update every second
                    }
                }
            }
        };
        handler.post(progressUpdateTask);
    }



    private boolean isFFmpegDownload(DownloadItem item) {
        return ffmpegSessions.containsKey(item.getFileName());
    }


    private void cancelHttpDownload(String fileName) {
        HttpDownloaderBhub downloader = new HttpDownloaderBhub(this);
        boolean canceled = downloader.cancelDownload(fileName);
        if (canceled) {
            Toast.makeText(this, "Download canceled: " + fileName, Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "No active download found for: " + fileName, Toast.LENGTH_SHORT).show();
        }

        // Remove item from ongoingDownloads and reset progress
        synchronized (ongoingDownloads) {
            for (int i = 0; i < ongoingDownloads.size(); i++) {
                if (ongoingDownloads.get(i).getFileName().equals(fileName)) {
                    ongoingDownloads.remove(i); // Remove canceled item
                    break;
                }
            }
        }
        updateDownloadProgressDialog();
    }





    private void togglePauseDownload(long downloadId) {
        for (DownloadItem item : ongoingDownloads) {
            if (item.getDownloadId() == downloadId) {
                item.setPaused(!item.isPaused());
                break;
            }
        }
    }



    private final BroadcastReceiver downloadReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
            if (id != -1) {
                // Check if this ID matches an ongoing download
                for (DownloadItem item : ongoingDownloads) {
                    if (item.getDownloadId() == id) {
                        // Mark download as complete
                        item.setProgress(100);
                        updateDownloadProgressDialog(); // Refresh the dialog
                        Toast.makeText(context, "Download complete: " + item.getFileName(), Toast.LENGTH_SHORT).show();
                        break;
                    }
                }
            }
        }
    };


    private void updateDownloadProgressDialog() {
        if (ongoingDownloadsDialog != null && ongoingDownloadsDialog.isShowing()) {
            runOnUiThread(() -> {
                RecyclerView recyclerView = ongoingDownloadsDialog.findViewById(R.id.downloadsRecyclerView);
                if (recyclerView != null && recyclerView.getAdapter() != null) {
                    recyclerView.getAdapter().notifyDataSetChanged();
                }
            });
        }
    }




    // Maintain a set to track domains that have been added to the dialog
    static final Set<String> addedDomains = new HashSet<>();

    public void collectVideoLink(String videoUrl) {
        if (videoUrl == null || videoUrl.trim().isEmpty()) {
            Log.e("VideoLink", "Skipped null or empty video URL");
            return;
        }

        // Handle master.m3u8 links
        if (videoUrl.contains("master.m3u8")) {
            Log.d("VideoLink", "Filtered master.m3u8 link: " + videoUrl);

            // Parse and derive resolution-specific links
            List<String> derivedLinks = parseM3u8Resolutions("", videoUrl);
            for (String derivedLink : derivedLinks) {
                synchronized (capturedVideoLinks) {
                    if (!capturedVideoLinks.contains(derivedLink)) {
                        capturedVideoLinks.add(derivedLink);
                        Log.d("VideoLink", "Added derived resolution link: " + derivedLink);

                        // Prefetch metadata for the newly added link
                        prefetchMetadata(derivedLink);
                    }
                }
            }
            return; // Do not add the master.m3u8 link
        }

        synchronized (capturedVideoLinks) {
            // Filter out unwanted links
            if (videoUrl.contains(".ts")) {
                Log.d("VideoLink", "Filtered out .ts link: " + videoUrl);
                return;
            }

            if (videoUrl.contains("preview") || videoUrl.contains("videopreview") || videoUrl.contains("tbv") ||
                    videoUrl.contains("library") || videoUrl.contains("blob") || videoUrl.contains("banner") ||
                    videoUrl.contains("collector") || videoUrl.contains("www.burmahub.eu.org") || videoUrl.contains("TPL") ||
                    videoUrl.contains("thumb") || videoUrl.contains("templates") || videoUrl.contains("creatives") ||
                    videoUrl.contains("pre_videos") || videoUrl.contains("site_version") || videoUrl.contains("TEST") ||
                    videoUrl.contains("tsvideo.sacdnssedge.com") || videoUrl.contains("javtiful") ||
                    videoUrl.contains("?rnd=") || videoUrl.contains("init-v1-a1")) {

                Log.d("VideoLink", "Filtered out unwanted link: " + videoUrl);
                return;
            }


            // Check if the URL contains "us.archive.org"
            if (videoUrl.contains("us.archive.org")) {
                // Add only the first captured link with this domain
                if (addedDomains.contains("us.archive.org")) {
                    Log.d("VideoLink", "Skipped additional link from us.archive.org: " + videoUrl);
                    return;
                } else {
                    addedDomains.add("us.archive.org");
                    capturedVideoLinks.add(videoUrl); // Ensure the link is added to capturedVideoLinks
                    Log.d("VideoLink", "Added first link from us.archive.org: " + videoUrl);

                }

                // Prefetch metadata for this specific link
                prefetchMetadata(videoUrl);

                return; // Exit after processing the link
            }


            // Handle .m3u8 links and parse immediately
            if (videoUrl.endsWith(".m3u8") && !capturedVideoLinks.contains(videoUrl)) {
                capturedVideoLinks.add(videoUrl);
                Log.d("VideoLink", "M3U8 link added for parsing: " + videoUrl);
                fetchAndParseM3u8(videoUrl);

                // Prefetch metadata for .m3u8 links
                prefetchMetadata(videoUrl);
                return;
            }

            // Add direct links
            if (!capturedVideoLinks.contains(videoUrl)) {
                capturedVideoLinks.add(videoUrl);
                Log.d("VideoLink", "Direct link added: " + videoUrl);

                // Prefetch metadata for direct links
                prefetchMetadata(videoUrl);
            }
        }
    }






    private void prefetchMetadata(String videoUrl) {
        if (!capturedVideoLinks.get(capturedVideoLinks.size() - 1).equals(videoUrl)) {
            Log.d("MetadataPrefetch", "Skipping metadata fetch for non-last link: " + videoUrl);
            return;
        }

        new Thread(() -> {
            if (!cachedResolutions.containsKey(videoUrl)) {
                fetchVideoResolution(videoUrl, new TextView(this));
            }
            if (!cachedSizes.containsKey(videoUrl)) {
                fetchVideoSize(videoUrl, new TextView(this));
            }
            if (!cachedDurations.containsKey(videoUrl)) {
                fetchVideoDuration(videoUrl, new TextView(this));
            }
            updateDownloadLinksDialog();
        }).start();
    }




    private List<String> parseM3u8Resolutions(String m3u8Content, String baseUrl) {
        List<String> resolutionLinks = new ArrayList<>();
        String basePath = baseUrl.substring(0, baseUrl.lastIndexOf('/') + 1);

        // Check for "multi=" in the m3u8Content and handle it
        if (baseUrl.contains("multi=")) {
            Log.d("VideoLink", "Multi-resolution m3u8 detected: " + baseUrl);

            // Extract resolutions from "multi="
            String resolutionSection = baseUrl.substring(baseUrl.indexOf("multi=") + 6, baseUrl.lastIndexOf("/"));
            String[] resolutionEntries = resolutionSection.split(",");

            for (String entry : resolutionEntries) {
                if (entry.contains(":")) {
                    // Extract resolution (e.g., "480p" from "854x480:480p:")
                    String resolution = entry.split(":")[1].replace(":", "").trim();
                    if (resolution.endsWith("p")) {
                        // Append resolution with proper handling of base path
                        String resolutionLink = basePath + resolution + ".av1.mp4.m3u8";
                        // Ensure no double slashes in the resulting URL
                        resolutionLink = resolutionLink.replaceAll("([^:])/+", "$1/");

                        resolutionLinks.add(resolutionLink);
                        Log.d("VideoLink", "Derived multi= resolution link: " + resolutionLink);
                    }
                }
            }
            return resolutionLinks; // Return early since "multi=" was handled
        }

        // Parse #EXT-X-STREAM-INF entries for resolution-specific links
        Pattern pattern = Pattern.compile("#EXT-X-STREAM-INF:.*?RESOLUTION=\\d+x\\d+.*?\\n(.+)");
        Matcher matcher = pattern.matcher(m3u8Content);

        while (matcher.find()) {
            String relativePath = matcher.group(1).trim();
            // Construct the full URL for the resolution-specific stream
            String resolutionLink = relativePath.startsWith("http") ? relativePath : basePath + relativePath;
            resolutionLinks.add(resolutionLink.replaceAll("([^:])/+", "$1/")); // Normalize slashes
            Log.d("VideoLink", "Parsed resolution link: " + resolutionLink);  // Log parsed resolutions
        }

        // Log to verify if multiple resolutions are found
        if (resolutionLinks.isEmpty()) {
            Log.d("ResolutionLinks", "No resolution links found in m3u8 content.");
        }

        return resolutionLinks;
    }



    private void fetchAndParseM3u8(String m3u8Url) {
        new Thread(() -> {
            try {
                OkHttpClient client = new OkHttpClient();
                Request request = new Request.Builder()
                        .url(m3u8Url)
                        .header("User-Agent", "Mozilla/5.0")
                        .build();

                Response response = client.newCall(request).execute();
                try {
                    if (response.isSuccessful()) {
                        String m3u8Content = response.body().string(); // Consume the response body

                        // Parse m3u8 content to extract resolution links
                        List<String> resolutionLinks = parseM3u8Resolutions(m3u8Content, m3u8Url);

                        // Add resolution links to the capturedVideoLinks list
                        synchronized (capturedVideoLinks) {
                            for (String link : resolutionLinks) {
                                if (!capturedVideoLinks.contains(link)) {
                                    capturedVideoLinks.add(link);
                                    prefetchMetadata(link); // Prefetch metadata for each resolution link
                                }
                            }
                        }
                        updateDownloadLinksDialog(); // Refresh dialog
                    }
                } finally {
                    response.close(); // Ensure the response is closed
                }
            } catch (Exception e) {
                Log.e("FetchM3u8", "Error: " + e.getMessage());
            }
        }).start();
    }



    private void updateDownloadLinksDialog() {
        runOnUiThread(() -> {
            if (ongoingDownloadsDialog != null && ongoingDownloadsDialog.isShowing()) {
                RecyclerView recyclerView = ongoingDownloadsDialog.findViewById(R.id.downloadLinksRecyclerView);
                if (recyclerView != null && recyclerView.getAdapter() != null) {
                    recyclerView.getAdapter().notifyDataSetChanged();
                }
            }
        });
    }


    //M3U8 Retry Function Methods
    private void handleRetryAction(DownloadItem item) {
        String originalPageUrl = item.getWebPageUrl(); // Ensure this stores the original webpage

        if (originalPageUrl == null || !originalPageUrl.startsWith("http")) {
            Toast.makeText(this, "Invalid URL for retry: " + item.getFileName(), Toast.LENGTH_SHORT).show();
            return;
        }

        // Mark download as failed so retry button appears
        item.setFailed(true);
        updateDownloadProgressDialog();

        // Close the download dialog before navigating
        if (ongoingDownloadsDialogRef != null) {
            AlertDialog dialog = ongoingDownloadsDialogRef.get();
            if (dialog != null) {
                dialog.dismiss();
            }
        }

        // Open the full webpage where the video is embedded
        openWebpageForRetry(originalPageUrl);
    }

    private void openWebpageForRetry(String pageUrl) {
        if (webView != null) {
            webView.loadUrl(pageUrl); // Load the original webpage (not the direct video link)
        }
    }





    private final Map<String, FFmpegSession> ffmpegSessions = new HashMap<>(); // Track FFmpeg sessions

    public void downloadM3u8WithFFmpeg(String m3u8Url, String outputFileName) {

        if (m3u8Url == null || m3u8Url.isEmpty()) {
            Toast.makeText(this, "Invalid M3U8 URL.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Fetch the total duration before starting the download
        fetchTotalDuration(m3u8Url);

        // Step 2: Get the custom file name based on the webpage title or URL
        String pageTitle = getPageTitle(webView.getUrl());
        String fileName = pageTitle != null && !pageTitle.isEmpty()
                ? sanitizeFileName(pageTitle) + ".mp4"
                : extractFileNameFromUrl(m3u8Url);

        // Step 3: Always use the public Downloads directory for all Android versions
        File downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        File filePath = new File(downloadDir, ensureUniqueFileName(fileName));  // Use ensureUniqueFileName here

        // Request WRITE_EXTERNAL_STORAGE permission if not granted (for Android 9 and below)
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "No write permission. Cannot start download.", Toast.LENGTH_SHORT).show();
            requestWritePermission();
            return;
        }

        // Ensure the file name is unique to prevent overwriting
        String finalOutputPath = filePath.getAbsolutePath();

        // Step 4: Add the download to the ongoing downloads list
        DownloadItem downloadItem = new DownloadItem(fileName, System.currentTimeMillis());
        downloadItem.setWebPageUrl(webView.getUrl()); // Store the correct webpage URL
        downloadItem.setProgress(0); // Initial progress
        downloadItem.setOriginalUrl(m3u8Url);
        ongoingDownloads.add(downloadItem);
        updateDownloadProgressDialog(); // Refresh dialog UI (if open)

        // Step 5: Prepare the FFmpeg command
        String ffmpegCommand = "-headers \"User-Agent: Mozilla/5.0\" -i " + m3u8Url + " -c copy \"" + finalOutputPath + "\"";

        // Execute FFmpeg command with FFmpegKit and track the session
        FFmpegSession session = FFmpegKit.executeAsync(ffmpegCommand,
                completedSession -> runOnUiThread(() -> {
                    // Handle session completion
                    if (completedSession.getReturnCode().isSuccess()) {
                        downloadItem.setProgress(100);
                        Toast.makeText(this, "Download complete: " + new File(finalOutputPath).getName(), Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Failed to download video: " + completedSession.getFailStackTrace(), Toast.LENGTH_SHORT).show();
                        downloadItem.setFailed(true); // Mark as failed
                    }
                    ffmpegSessions.remove(downloadItem.getFileName()); // Clean up session
                    updateDownloadProgressDialog(); // Refresh UI
                }),
                log -> {
                    // Handle log callback for progress parsing
                    String message = log.getMessage();
                    if (message.contains("time=")) {
                        int progress = estimateProgressFromLog(message);
                        downloadItem.setProgress(progress);
                        runOnUiThread(this::updateDownloadProgressDialog);
                    }
                },
                statistics -> {
                    // Optionally handle statistics
                }
        );

        // Track the session for this download
        ffmpegSessions.put(downloadItem.getFileName(), session);
    }





    // Cancel the FFmpeg download and clean up files
    private void cancelFFmpegDownload(String fileName) {
        FFmpegSession session = ffmpegSessions.get(fileName);
        if (session != null) {
            Log.d("DownloadCancel", "Attempting to cancel FFmpeg session for file: " + fileName);

            // Cancel the FFmpeg session
            FFmpegKit.cancel();

            // Add a delay to ensure FFmpeg terminates
            new Handler().postDelayed(() -> {
                // Remove from session tracking
                ffmpegSessions.remove(fileName);

                // Ensure FFmpeg is fully terminated before cleaning up files
                Log.d("DownloadCancel", "Session canceled for file: " + fileName);
                cleanupPartialFilesFFmpeg(fileName);
            }, 3000); // Wait 3 seconds before cleanup

            Toast.makeText(this, "Download canceled.", Toast.LENGTH_SHORT).show();
        } else {
            Log.d("DownloadCancel", "No active FFmpeg session found for file: " + fileName);
            Toast.makeText(this, "No active download found to cancel.", Toast.LENGTH_SHORT).show();
        }
    }



    // Clean up partial files for a canceled download
    private void cleanupPartialFilesFFmpeg(String fileName) {
        // Determine the file path based on Android version
        File filePath;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            // For Android 9 and below, use public storage
            filePath = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), fileName);
        } else {
            // For Android 10 and above, use app-specific storage
            filePath = new File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), fileName);
        }

        // Log the file path for debugging purposes
        Log.d("FileCleanup", "Attempting to delete file: " + filePath.getAbsolutePath());

        // Retry deleting the file in case of failure due to file lock
        boolean deleted = deleteFileWithRetry(filePath, 5); // Retry up to 5 times
        if (deleted) {
            Log.d("FileCleanup", "Partial file deleted: " + filePath.getAbsolutePath());
        } else {
            Log.e("FileCleanup", "Failed to delete partial file after retries: " + filePath.getAbsolutePath());
        }
    }



    // Retry file deletion a few times with a short delay and log each attempt
    private boolean deleteFileWithRetry(File file, int retries) {
        for (int i = 0; i < retries; i++) {
            Log.d("FileCleanup", "Attempt " + (i+1) + " to delete file: " + file.getAbsolutePath());
            if (file.exists() && file.delete()) {
                Log.d("FileCleanup", "File successfully deleted on attempt " + (i+1));
                return true; // File deleted successfully
            }
            try {
                Thread.sleep(500); // Wait 500ms before retrying
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        Log.e("FileCleanup", "Failed to delete file after " + retries + " attempts: " + file.getAbsolutePath());
        return false; // Failed to delete after retries
    }





    // Extract the webpage title or fallback to "Unknown"
    private String getPageTitle(String url) {
        return webView != null && webView.getTitle() != null ? webView.getTitle().trim() : null;
    }

    // Extract a filename from the URL if the title is unavailable
    private String extractFileNameFromUrl(String url) {
        try {
            // Extract the filename from the last '/' and sanitize
            String rawName = url.substring(url.lastIndexOf('/') + 1).split("\\?")[0];
            return sanitizeFileName(rawName);
        } catch (Exception e) {
            return "downloaded_file.mp4"; // Fallback to a default name if extraction fails
        }
    }


    // Ensure a unique filename in the Downloads directory
    private String ensureUniqueFileName(String fileName) {
        File downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        File outputFile = new File(downloadDir, fileName);

        String baseName = fileName.substring(0, fileName.lastIndexOf('.'));
        String extension = fileName.substring(fileName.lastIndexOf('.'));
        int count = 1;

        // Check if the file already exists and append a number if it does
        while (outputFile.exists()) {
            outputFile = new File(downloadDir, baseName + " (" + count + ")" + extension);
            count++;
        }

        // Return only the file name, not the full path
        return outputFile.getName();
    }


    private void saveOngoingDownloads() {
        SharedPreferences sharedPreferences = getSharedPreferences("DownloadPrefs", MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();

        // Convert the ongoingDownloads list to JSON
        Gson gson = new Gson();
        String json = gson.toJson(ongoingDownloads);

        // Save the JSON to SharedPreferences
        editor.putString("ongoingDownloads", json);
        editor.apply();
    }


    private void loadOngoingDownloads() {
        SharedPreferences sharedPreferences = getSharedPreferences("DownloadPrefs", MODE_PRIVATE);
        String json = sharedPreferences.getString("ongoingDownloads", null);

        if (json != null) {
            Gson gson = new Gson();
            Type type = new TypeToken<List<DownloadItem>>() {}.getType();
            List<DownloadItem> savedDownloads = gson.fromJson(json, type);

            // Restore the saved downloads
            ongoingDownloads.clear();
            ongoingDownloads.addAll(savedDownloads);
        }
    }


    @Override
    protected void onPause() {
        super.onPause();
        saveOngoingDownloads(); // Save ongoing downloads when activity is paused
    }

    @Override
    protected void onStop() {
        super.onStop();
        saveOngoingDownloads(); // Ensure data is saved before the activity stops
    }


    // Sanitize the filename by replacing invalid characters
    private String sanitizeFileName(String name) {
        // Replace invalid file system characters with underscores
        name = name.replaceAll("[\\\\/:*?\"<>|]", "_");

        // Collapse multiple spaces into a single space
        name = name.replaceAll("\\s+", " ").trim();

        // Remove consecutive dashes and ensure the name is well-formed
        return name.replaceAll("-+", "-");
    }




    // Estimate progress percentage based on FFmpeg logs
    private int estimateProgressFromLog(String logMessage) {
        try {
            String timeString = logMessage.substring(logMessage.indexOf("time=") + 5, logMessage.indexOf(" bitrate=")).trim();
            String[] timeParts = timeString.split(":");
            int hours = Integer.parseInt(timeParts[0]);
            int minutes = Integer.parseInt(timeParts[1]);
            float seconds = Float.parseFloat(timeParts[2]);

            float elapsedTime = hours * 3600 + minutes * 60 + seconds;
            float totalDuration = getTotalDurationInSeconds(); // Fetch total duration
            return totalDuration > 0 ? Math.min(100, (int) ((elapsedTime / totalDuration) * 100)) : 0;
        } catch (Exception e) {
            return 0; // Fallback to 0% on error
        }
    }

    // Placeholder: Fetch the total duration dynamically if needed
    private float getTotalDurationInSeconds() {
        return totalDurationInSeconds; // Assume you are fetching it elsewhere
    }



    private float totalDurationInSeconds = 0;

    private void fetchTotalDuration(String m3u8Url) {
        String ffmpegCommand = "-i " + m3u8Url;

        FFmpegKit.executeAsync(ffmpegCommand,
                session -> {
                    String logs = session.getOutput();
                    if (logs != null) {
                        totalDurationInSeconds = parseDurationFromLogs(logs);
                    }
                },
                log -> Log.d("FFmpegLog", log.getMessage()),
                statistics -> Log.d("FFmpegStats", "Statistics updated")
        );
    }

    private float parseDurationFromLogs(String logs) {
        try {
            // Extract duration using regex from logs
            Pattern pattern = Pattern.compile("Duration: (\\d+):(\\d+):(\\d+\\.\\d+)");
            Matcher matcher = pattern.matcher(logs);
            if (matcher.find()) {
                int hours = Integer.parseInt(matcher.group(1));
                int minutes = Integer.parseInt(matcher.group(2));
                float seconds = Float.parseFloat(matcher.group(3));
                return hours * 3600 + minutes * 60 + seconds;
            }
        } catch (Exception e) {
            Log.e("DurationParsing", "Error parsing duration: " + e.getMessage());
        }
        return 0;
    }



    private void fetchAndDownloadTs(String tsUrl, String outputFileName) {
        String inferredM3u8Url = tsUrl.substring(0, tsUrl.lastIndexOf('/') + 1) + "playlist.m3u8";

        new Thread(() -> {
            try {
                OkHttpClient client = new OkHttpClient();
                Request request = new Request.Builder()
                        .url(inferredM3u8Url)
                        .header("User-Agent", "Mozilla/5.0")
                        .build();

                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful()) {
                        // If a playlist exists, handle as .m3u8
                        fetchM3u8Content(inferredM3u8Url);
                    } else {
                        // No playlist found, fallback to downloading single .ts file
                        Log.e("FetchTS", "No playlist found for: " + tsUrl);
                        downloadSingleTsFile(tsUrl, outputFileName);
                    }
                }
            } catch (Exception e) {
                Log.e("FetchTS", "Error processing .ts: " + e.getMessage());
            }
        }).start();
    }

    private void downloadSingleTsFile(String tsUrl, String outputFileName) {
        // Sanitize the file name and remove query parameters
        String sanitizedFileName = tsUrl.substring(tsUrl.lastIndexOf('/') + 1).split("\\?")[0];

        // Determine the file path based on Android version
        File outputPath;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            // For Android 9 and below, use public storage
            outputPath = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), sanitizedFileName);

            // Request WRITE_EXTERNAL_STORAGE permission if not granted
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "No write permission. Cannot start download.", Toast.LENGTH_SHORT).show();
                requestWritePermission();
                return;
            }
        } else {
            // For Android 10 and above, use app-specific storage
            outputPath = new File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), sanitizedFileName);
        }

        // Ensure the file name is unique to prevent overwriting
        String finalOutputPath = ensureUniqueFileName(outputPath.getAbsolutePath());

        // Start the download of the single .ts file
        new Thread(() -> {
            try {
                OkHttpClient client = new OkHttpClient();
                Request request = new Request.Builder()
                        .url(tsUrl)
                        .header("User-Agent", "Mozilla/5.0")
                        .build();

                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        File file = new File(finalOutputPath);
                        try (FileOutputStream fos = new FileOutputStream(file)) {
                            fos.write(response.body().bytes());
                            runOnUiThread(() -> Toast.makeText(this, "Download complete: " + sanitizedFileName, Toast.LENGTH_SHORT).show());
                        }
                    } else {
                        Log.e("DownloadTsFile", "Failed to download .ts file: " + response.message());
                    }
                }
            } catch (Exception e) {
                Log.e("DownloadTsFile", "Error downloading .ts: " + e.getMessage());
            }
        }).start();
    }




    private List<String> parseAlternatePlaylists(String m3u8Content, String baseUrl) {
        List<String> playlists = new ArrayList<>();
        String basePath = baseUrl.substring(0, baseUrl.lastIndexOf('/') + 1);

        for (String line : m3u8Content.split("\n")) {
            if (!line.startsWith("#") && line.endsWith(".m3u8")) {
                if (line.startsWith("http")) {
                    playlists.add(line);
                } else {
                    playlists.add(basePath + line); // Handle relative URLs
                }
            }
        }
        return playlists;
    }


    public void clearCapturedLinks() {
        capturedVideoLinks.clear();
        capturedTsLinks.clear();
    }


    // Fetch and parse m3u8 file content
    private void fetchM3u8Content(String m3u8Url) {
        new Thread(() -> {
            try {
                OkHttpClient client = new OkHttpClient();
                Request request = new Request.Builder()
                        .url(m3u8Url)
                        .header("User-Agent", "Mozilla/5.0")
                        .build();

                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        String m3u8Content = response.body().string();
                        List<String> tsUrls = parseM3u8Content(m3u8Content, m3u8Url);

                        // Proceed to download and merge TS files
                        downloadAndMergeTs(tsUrls, "output.mp4");
                    } else if (response.code() == 404 || response.code() == 403) {
                        // Retry with alternate playlists
                        retryWithAlternatePlaylists(m3u8Url, "output.mp4");
                    } else {
                        Log.e("M3u8Error", "Response failed: " + response.message());
                    }
                }
            } catch (Exception e) {
                Log.e("M3u8Error", "Error fetching m3u8 content: " + e.getMessage());
            }
        }).start();
    }



    private void retryWithAlternatePlaylists(String m3u8Url, String outputFileName) {
        try {
            OkHttpClient client = new OkHttpClient();
            Request request = new Request.Builder()
                    .url(m3u8Url)
                    .header("User-Agent", "Mozilla/5.0")
                    .build();

            try (Response response = client.newCall(request).execute()) {
                if (response.isSuccessful()) {
                    String m3u8Content = response.body().string();
                    List<String> alternatePlaylists = parseAlternatePlaylists(m3u8Content, m3u8Url);

                    for (String playlist : alternatePlaylists) {
                        Log.d("M3u8Retry", "Trying alternate playlist: " + playlist);
                        fetchM3u8Content(playlist); // Recursive retry with alternate playlist
                    }
                }
            }
        } catch (Exception e) {
            Log.e("M3u8Retry", "Error retrying with alternate playlists: " + e.getMessage());
        }
    }


    // Parse TS segment URLs from m3u8 content
    private List<String> parseM3u8Content(String m3u8Content, String baseUrl) {
        List<String> tsUrls = new ArrayList<>();
        String decryptionKey = null;
        String iv = null;

        try {
            URL base = new URL(baseUrl);
            for (String line : m3u8Content.split("\n")) {
                if (line.startsWith("#EXT-X-KEY")) {
                    decryptionKey = extractDecryptionKey(line, baseUrl);
                    iv = extractIV(line);
                } else if (!line.startsWith("#") && !line.trim().isEmpty()) {
                    String tsUrl = new URL(base, line).toString();
                    tsUrls.add(tsUrl);
                }
            }
            if (decryptionKey != null) {
                downloadEncryptedTsFiles(tsUrls, decryptionKey, iv);
            } else {
                downloadAndMergeTs(tsUrls, "output.mp4");
            }
        } catch (Exception e) {
            Log.e("M3u8ParsingError", "Error parsing m3u8 content: " + e.getMessage());
        }
        return tsUrls;
    }


    private String extractDecryptionKey(String keyLine, String baseUrl) {
        try {
            String keyUrl = keyLine.split("URI=\"")[1].split("\"")[0];
            if (!keyUrl.startsWith("http")) {
                keyUrl = baseUrl.substring(0, baseUrl.lastIndexOf('/') + 1) + keyUrl;
            }
            OkHttpClient client = new OkHttpClient();
            Request request = new Request.Builder().url(keyUrl).build();

            try (Response response = client.newCall(request).execute()) {
                if (response.isSuccessful()) {
                    return response.body().string(); // Return the raw key
                }
            }
        } catch (Exception e) {
            Log.e("KeyFetchError", "Error fetching decryption key: " + e.getMessage());
        }
        return null;
    }


    private String extractIV(String keyLine) {
        if (keyLine.contains("IV=")) {
            return keyLine.split("IV=")[1].split(",")[0];
        }
        return null; // Default IV will be used
    }

    private void downloadEncryptedTsFiles(List<String> tsUrls, String decryptionKey, String iv) {
        try {
            OkHttpClient client = new OkHttpClient();
            String finalOutputPath = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) + "/output.mp4";

            List<String> decryptedFiles = new ArrayList<>();
            for (int i = 0; i < tsUrls.size(); i++) {
                String tsUrl = tsUrls.get(i);
                String encryptedFile = getExternalFilesDir(null) + "/segment_" + i + ".enc";
                String decryptedFile = getExternalFilesDir(null) + "/segment_" + i + ".ts";

                // Download encrypted TS file
                Request request = new Request.Builder().url(tsUrl).build();
                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful()) {
                        try (FileOutputStream fos = new FileOutputStream(new File(encryptedFile))) {
                            fos.write(response.body().bytes());
                        }

                        // Decrypt TS file
                        decryptFile(encryptedFile, decryptedFile, decryptionKey, iv);
                        decryptedFiles.add(decryptedFile);
                    }
                }
            }

            mergeTsFiles(decryptedFiles, finalOutputPath);
        } catch (Exception e) {
            Log.e("DownloadAndDecrypt", "Error: " + e.getMessage());
        }
    }

    private void decryptFile(String encryptedFile, String decryptedFile, String decryptionKey, String iv) throws Exception {
        String ffmpegCommand = "-decryption_key " + decryptionKey +
                (iv != null ? " -iv " + iv : "") +
                " -i " + encryptedFile + " -c copy " + decryptedFile;
        FFmpegKit.execute(ffmpegCommand);
    }



    private void downloadAndMergeTs(List<String> tsUrls, String outputFileName) {
        try {
            OkHttpClient client = new OkHttpClient();
            String finalOutputPath = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) + "/" + outputFileName;

            int batchSize = 50; // Number of TS files per batch
            List<String> temporaryBatchFiles = new ArrayList<>();
            for (int i = 0; i < tsUrls.size(); i += batchSize) {
                // Download a batch
                List<String> batchUrls = tsUrls.subList(i, Math.min(i + batchSize, tsUrls.size()));
                List<String> downloadedBatchFiles = new ArrayList<>();
                for (int j = 0; j < batchUrls.size(); j++) {
                    String tsUrl = batchUrls.get(j);
                    String tsFileName = getExternalFilesDir(null) + "/segment_" + i + "_" + j + ".ts";

                    Request request = new Request.Builder().url(tsUrl).build();
                    try (Response response = client.newCall(request).execute()) {
                        if (response.isSuccessful()) {
                            try (FileOutputStream fos = new FileOutputStream(new File(tsFileName))) {
                                fos.write(response.body().bytes());
                                downloadedBatchFiles.add(tsFileName);
                            }
                        }
                    }
                }

                // Merge the current batch into a single temporary file
                String batchOutputFile = getExternalFilesDir(null) + "/batch_" + (i / batchSize) + ".ts";
                mergeTsFiles(downloadedBatchFiles, batchOutputFile);
                temporaryBatchFiles.add(batchOutputFile);
            }

            // Merge all batch files into the final output
            mergeTsFiles(temporaryBatchFiles, finalOutputPath);

            // Cleanup
            cleanupTemporaryFiles(temporaryBatchFiles, null);
        } catch (Exception e) {
            Log.e("DownloadAndMerge", "Error: " + e.getMessage());
        }
    }



    private void mergeTsFiles(List<String> tsFiles, String outputFileName) {
        StringBuilder concatList = new StringBuilder();
        for (String tsFile : tsFiles) {
            concatList.append("file '").append(tsFile).append("'\n");
        }

        try {
            File listFile = new File(getExternalFilesDir(null), "fileList.txt");
            try (FileOutputStream fos = new FileOutputStream(listFile)) {
                fos.write(concatList.toString().getBytes());
            }

            String ffmpegCommand = "-f concat -safe 0 -i " + listFile.getAbsolutePath() + " -c copy "
                    + Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) + "/" + outputFileName;

            FFmpegKit.executeAsync(ffmpegCommand, session -> {
                runOnUiThread(() -> {
                    if (session.getReturnCode().isSuccess()) {
                        Toast.makeText(this, "Downloaded: " + outputFileName, Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "FFmpeg Error", Toast.LENGTH_SHORT).show();
                    }
                    cleanupTemporaryFiles(tsFiles, listFile); // Cleanup
                });
            });
        } catch (Exception e) {
            Log.e("MergeTsFiles", "Error: " + e.getMessage());
        }
    }

    private void cleanupTemporaryFiles(List<String> tsFiles, File listFile) {
        for (String tsFile : tsFiles) {
            new File(tsFile).delete();
        }
        listFile.delete();

    }




    void fetchVideoLinksFromHtml(String url) {
        // Validate the URL to ensure it is an HTTP/HTTPS URL
        if (!isValidHttpUrl(url)) {
            Log.e("Invalid URL", "Unsupported URL scheme: " + url);
            return;
        }

        new Thread(() -> {
            OkHttpClient client = new OkHttpClient();
            Request request = new Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0")
                    .build();

            try (Response response = client.newCall(request).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    String htmlContent = response.body().string();
                    List<String> videoLinks = parseVideoLinksFromHtml(htmlContent, url);

                    runOnUiThread(() -> {
                        for (String videoLink : videoLinks) {
                            collectVideoLink(videoLink);
                        }
                    });
                } else {
                    Log.e("OkHttp", "Failed to fetch HTML: " + response.message());
                }
            } catch (Exception e) {
                Log.e("OkHttpError", "Error fetching video links: " + e.getMessage());
            }
        }).start();
    }

    // Helper method to validate URL scheme
    private boolean isValidHttpUrl(String url) {
        return url.startsWith("http://") || url.startsWith("https://");
    }



    private List<String> parseVideoLinksFromHtml(String html, String baseUrl) {
        List<String> videoLinks = new ArrayList<>();
        String regex = "(https?:\\/\\/.+?\\.(mp4|m3u8|webm|avi|mkv|mov|wmv|flv|m4v))";
        Pattern pattern = Pattern.compile(regex);
        Matcher matcher = pattern.matcher(html);

        while (matcher.find()) {
            try {
                String link = matcher.group();
                URL resolvedUrl = new URL(new URL(baseUrl), link); // Resolve relative URLs
                videoLinks.add(resolvedUrl.toString());
            } catch (Exception e) {
                Log.e("URLResolutionError", "Error resolving URL: " + e.getMessage());
            }
        }
        return videoLinks;
    }



    String refreshToken(String expiredUrl) {
        try {
            OkHttpClient client = new OkHttpClient();
            Request request = new Request.Builder()
                    .url(expiredUrl)
                    .header("User-Agent", "Mozilla/5.0")
                    .build();

            try (Response response = client.newCall(request).execute()) {
                if (response.isSuccessful()) {
                    String refreshedUrl = response.request().url().toString();
                    if (!refreshedUrl.equals(expiredUrl)) {
                        return refreshedUrl; // Return only if the URL is different
                    }
                }
            }
        } catch (Exception e) {
            Log.e("TokenRefresh", "Failed to refresh token: " + e.getMessage());
        }
        return null; // Return null for invalid refresh attempts
    }




    private void initUIComponents() {
        offlineScreen = findViewById(R.id.offlineScreen);
        offlineScreen.setVisibility(View.GONE);

        swipeRefreshLayout = findViewById(R.id.swipeContainer);

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Loading...");
        progressDialog.setCancelable(false);

        ImageView fabImageView = findViewById(R.id.fab);
        Glide.with(this).load(R.drawable.fab_img).into(fabImageView);

        // ImageView initialization for the FAB
        ImageView fab = findViewById(R.id.fab);
        fab.setOnClickListener(view -> {

            //click animation
            view.animate().scaleX(1.1f).scaleY(1.1f).setDuration(100).withEndAction(() ->
                    view.animate().scaleX(1.0f).scaleY(1.0f).setDuration(100)
            ).start();

            if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                drawerLayout.closeDrawer(GravityCompat.START);
            } else {
                drawerLayout.openDrawer(GravityCompat.START);
            }
        });

    }



    private void setupSwipeRefresh() {
        swipeRefreshLayout.setOnRefreshListener(() -> {
            if (!CheckNetwork.isInternetAvailable(MainActivity.this)) {
                webView.loadUrl("file:///android_asset/error_page.html");
                swipeRefreshLayout.setRefreshing(false); // Stop the refresh indicator
            } else {
                webView.clearCache(true);
                webView.reload();
            }
        });
    }



    private void setupOnBackPressedCallback() {
        OnBackPressedCallback callback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                } else if (webView.isFocused() && webView.canGoBack()) {
                    webView.goBack();
                } else {
                    showExitDialog();
                }
            }
        };
        getOnBackPressedDispatcher().addCallback(this, callback);
    }


    private void showExitDialog() {
        new AlertDialog.Builder(MainActivity.this)
                .setTitle("EXIT")
                .setMessage("Are you sure you want to close this app?")
                .setPositiveButton("Yes", (dialog, which) -> finish())
                .setNegativeButton("No", null)
                .show();
    }


    private void setupCrashHandlers() {
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            FirebaseCrashlytics.getInstance().recordException(throwable);
            System.exit(1);
        });
    }


    private void registerNetworkReceiver() {
        networkChangeReceiver = new NetworkChangeReceiver(this);
        IntentFilter filter = new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION);
        registerReceiver(networkChangeReceiver, filter);
    }


    private void hideOfflineScreen() {
        View offlineScreen = findViewById(R.id.offlineScreen);
        offlineScreen.setVisibility(View.GONE);
    }


    private void handleDynamicLink() {
        FirebaseDynamicLinks.getInstance()
                .getDynamicLink(getIntent())
                .addOnSuccessListener(this, pendingDynamicLinkData -> {
                    Uri deepLink = pendingDynamicLinkData != null ? pendingDynamicLinkData.getLink() : null;
                    String url = deepLink != null ? deepLink.toString() : "https://www.burmahub.eu.org";
                    webView.loadUrl(url);
                })
                .addOnFailureListener(this, e -> {
                    // Handle any error that occurred while retrieving the dynamic link
                    Log.e(TAG, "Error getting dynamic link: " + e.getMessage());
                });
    }


    @Override
    protected void onDestroy() {
        super.onDestroy();
        AlertDialog dialog = ongoingDownloadsDialogRef != null ? ongoingDownloadsDialogRef.get() : null;
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        }

        if (bannerHandler != null) {
            bannerHandler.removeCallbacksAndMessages(null); // Clean up the handler
        }

        // Unregister the downloadReceiver
        unregisterReceiver(downloadReceiver);
        // Unregister the BroadcastReceiver when the activity is destroyed
        unregisterReceiver(networkChangeReceiver);
    }

    @Override
    protected void onResume() {
        super.onResume();
        retryFailedDownloads(); // Retry any failed downloads when the app resumes
    }


    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        webView.saveState(outState);
    }

    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        webView.restoreState(savedInstanceState);
    }

    public class MyWebChromeClient extends WebChromeClient {
        private final FloatingActionButton fab;

        @SuppressLint("SetJavaScriptEnabled")
        public MyWebChromeClient(FloatingActionButton fab) {
            this.fab = fab;
        }

        @Override
        public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
            // Prevent pop-up window creation
            Log.d("WebChromeClientDemo", "Blocked pop-up window attempt");
            return false;  // Returning false prevents the pop-up
        }

        // Enable fullscreen mode for HTML5 videos
        private void enterFullscreen(View view, CustomViewCallback callback) {
            if (getSupportActionBar() != null) getSupportActionBar().hide();
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            webView.setVisibility(View.GONE);
            ViewGroup fullscreenContainer = findViewById(R.id.fullscreenContainer);
            fullscreenContainer.addView(view);
            fullscreenContainer.setVisibility(View.VISIBLE);
            fullscreenContainer.bringToFront();
            if (fab != null) fab.setVisibility(View.GONE); // Hide FAB
            findViewById(R.id.controlDownloadButton).setVisibility(View.GONE); //hide progress button
        }

        private void exitFullscreen() {
            if (getSupportActionBar() != null) getSupportActionBar().show();
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            ViewGroup fullscreenContainer = findViewById(R.id.fullscreenContainer);
            fullscreenContainer.removeAllViews();
            fullscreenContainer.setVisibility(View.GONE);
            webView.setVisibility(View.VISIBLE);
            if (fab != null) fab.setVisibility(View.VISIBLE); // Show FAB
            findViewById(R.id.controlDownloadButton).setVisibility(View.VISIBLE);
        }

        @Override
        public void onShowCustomView(View view, CustomViewCallback callback) {
            try {
                super.onShowCustomView(view, callback);
                enterFullscreen(view, callback);
            } catch (Exception e) {
                Log.e(TAG, "Error entering fullscreen", e);
                FirebaseCrashlytics.getInstance().recordException(e);
            }
        }

        @Override
        public void onHideCustomView() {
            try {
                super.onHideCustomView();
                exitFullscreen();
            } catch (Exception e) {
                Log.e(TAG, "Error exiting fullscreen", e);
                FirebaseCrashlytics.getInstance().recordException(e);
            }
        }

    }

    private void openUrlInWebView(String url) {
        drawerLayout.closeDrawers();
        webView.loadUrl(url);
    }

    public static class CheckNetwork {

        public static boolean isInternetAvailable(Context context) {
            ConnectivityManager connectivityManager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (connectivityManager != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    NetworkCapabilities networkCapabilities = connectivityManager.getNetworkCapabilities(connectivityManager.getActiveNetwork());
                    return networkCapabilities != null && (
                            networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                                    networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                                    networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ||
                                    networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                    );
                } else {
                    NetworkInfo networkInfo = connectivityManager.getActiveNetworkInfo();
                    return networkInfo != null && networkInfo.isConnected();
                }
            }
            return false;
        }

    }



    public static class NetworkChangeReceiver extends BroadcastReceiver {

        private final MainActivity activity;

        public NetworkChangeReceiver(MainActivity activity) {
            this.activity = activity;
        }

        @Override
        public void onReceive(Context context, Intent intent) {
            if (!CheckNetwork.isInternetAvailable(context)) {
                // Load error_page.html into the WebView
                WebView webView = activity.findViewById(R.id.webView); // Replace with your WebView's ID
                webView.loadUrl("file:///android_asset/error_page.html");
            } else {
                // Reload the web content or hide the offline indicator
                activity.hideOfflineScreen();
            }
        }
    }



    private void checkForUpdate() {
        String jsonUrl = "https://drive.google.com/uc?export=download&id=1VsfIBF71Ah-ZZmOSlx3_YW_J4pXUWeGp"; // Force update

        OkHttpClient client = new OkHttpClient();
        Request request = new Request.Builder().url(jsonUrl).build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e("UpdateCheck", "Failed to fetch update info: " + e.getMessage());
                runOnUiThread(() ->
                        Toast.makeText(MainActivity.this, "APP UPDATED LATEST VERSION!", Toast.LENGTH_SHORT).show()
                );
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful() && response.body() != null) {
                    try {
                        String jsonData = response.body().string();
                        JSONObject jsonObject = new JSONObject(jsonData);

                        String downloadLink = jsonObject.optString("downloadLink", null);
                        String imageUrl = jsonObject.optString("imageUrl", null);

                        if (downloadLink != null && !downloadLink.isEmpty()) {
                            // Update found, show the update dialog
                            runOnUiThread(() -> showForceUpdateDialog(downloadLink, imageUrl));
                        } else {
                            // No update information found
                            runOnUiThread(() ->
                                    Toast.makeText(MainActivity.this, "Latest Version", Toast.LENGTH_SHORT).show()
                            );
                        }
                    } catch (JSONException e) {
                        Log.e("UpdateCheck", "Failed to parse JSON: " + e.getMessage());
                        runOnUiThread(() ->
                                Toast.makeText(MainActivity.this, "APP UPDATED LATEST VERSION!", Toast.LENGTH_SHORT).show()
                        );
                    }
                } else {
                    Log.e("UpdateCheck", "Failed to fetch update JSON");
                    runOnUiThread(() ->
                            Toast.makeText(MainActivity.this, "Failed to check for updates. Need VPN.", Toast.LENGTH_SHORT).show()
                    );
                }
            }
        });
    }


    private void showForceUpdateDialog(String downloadLink, String imageUrl) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_force_update, null);
        builder.setView(dialogView);
        builder.setCancelable(false);

        ImageView imageView = dialogView.findViewById(R.id.ic_offline_image);
        Button downloadButton = dialogView.findViewById(R.id.downloadButton);

        // Load image if available
        if (imageUrl != null && !imageUrl.isEmpty()) {
            Glide.with(this).load(imageUrl).into(imageView);
        } else {
            imageView.setVisibility(View.GONE); // Hide if no image provided
        }

        downloadButton.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(downloadLink));
            startActivity(intent);
        });

        AlertDialog dialog = builder.create();
        dialog.show();
    }


}

package com.bhubx2.burmahub2;

import static android.content.ContentValues.TAG;

import android.graphics.Bitmap;
import android.net.Uri;
import android.util.Log;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.widget.Toast;

import androidx.annotation.NonNull;

import org.json.JSONArray;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Set;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class WebViewClient extends android.webkit.WebViewClient {
    private final MainActivity mainActivity;
    private final BlockedHostsManager blockedHostsManager;
    private final String blockedImageUrl;

    public WebViewClient(MainActivity mainActivity, String blockedImageUrl) {
        this.mainActivity = mainActivity;
        this.blockedHostsManager = new BlockedHostsManager();
        this.blockedImageUrl = blockedImageUrl;

        blockedHostsManager.loadBlockedHosts(new BlockedHostsManager.LoadBlockedHostsCallback() {
            @Override
            public void onHostsLoaded(Set<String> hosts) {
                // Handle loaded hosts if needed
            }

            @Override
            public void onHostsLoadFailed() {
                Log.e(TAG, "Failed to load blocked hosts.");
            }
        });
    }

    @Override
    public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
        handleWebViewError(view, errorCode, description);
    }

    private void handleWebViewError(WebView view, int errorCode, String description) {
        // Check network availability before deciding the error handling flow
        if (!mainActivity.isNetworkAvailable()) {
            // Show offline error page if no network is available
            view.loadUrl("file:///android_asset/error_page.html");
            showErrorMessage("လိုင်းကျနေပါတယ်.. ပြန်လည်စစ်ဆေးပါ!!!");
            return;
        }

        // Attempt to reload for certain errors
        switch (errorCode) {
            case ERROR_TIMEOUT:
                showErrorMessage("The connection timed out. Retrying...");
                view.reload(); // Retry loading the page
                break;
            case ERROR_HOST_LOOKUP:
                showErrorMessage("Unable to find the server. Retrying...");
                view.reload(); // Retry loading the page
                break;
            default:
                showErrorMessage("An error occurred: " + description);
                view.loadUrl("file:///android_asset/error_page.html"); // Fallback to error page
                break;
        }
    }


    private void showErrorMessage(String message) {
        Toast.makeText(mainActivity, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
        String url = request.getUrl().toString();
        if (blockedHostsManager.isBlocked(url)) {
            Log.d(TAG, "Blocked URL: " + url);
            return true;
        } else {
            Log.d(TAG, "Allowed URL: " + url);
            view.loadUrl(url);
            return false;
        }
    }


    @Override
    public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
        Uri uri = request.getUrl();
        if (uri == null) {
            Log.e(TAG, "Request URL is null, skipping interception");
            return super.shouldInterceptRequest(view, request);
        }

        String url = uri.toString();

        if (url.isEmpty()) {
            Log.e(TAG, "Invalid URL: " + url);
            return super.shouldInterceptRequest(view, request);
        }

        // Allow all requests to or from specific domains
        String host = uri.getHost();
        String referer = request.getRequestHeaders().get("Referer"); // Fetch the referrer if available
        if ((host != null && (host.equals("www.burmahub.eu.org") || host.equals("@@@.com") || host.equals("@@@@.com"))) ||
                (referer != null && (referer.contains("burmahub.eu.org") || referer.contains("@@@.com") || referer.contains("@@@@.com")))) {
            Log.d(TAG, "Allowing all requests for specific domains: " + url);
            return super.shouldInterceptRequest(view, request); // Skip filtering for these domains or their resources
        }

        // Block unwanted hosts
        if (blockedHostsManager.isBlocked(url)) {
            Log.d(TAG, "Blocked Request for URL: " + url);

            InputStream blockedStream = getInputStream();
            return new WebResourceResponse("text/html", "UTF-8", blockedStream);
        }

        // Detect link type and process
        String linkType = mainActivity.detectLinkType(url);
        if (!"UNKNOWN".equals(linkType)) {
            String resolvedUrl = resolveRedirect(url);
            if (resolvedUrl != null) { // Ensure resolvedUrl is valid
                Log.d(TAG, "Resolved Video URL: " + resolvedUrl);
                mainActivity.collectVideoLink(resolvedUrl);
            } else {
                Log.e(TAG, "Failed to resolve URL: " + url);
            }
        } else {
            Log.d(TAG, "Unhandled URL type: " + url);
        }

        return super.shouldInterceptRequest(view, request);
    }

    @NonNull
    private InputStream getInputStream() {
        String imageUrl = blockedImageUrl != null ? blockedImageUrl :
                "https://ia600809.us.archive.org/3/items/video_2025-02-05_20-05-22/GW-smallAD.gif";

        String blockedPageHtml = "<html>" +
                "<head>" +
                "<style>" +
                "body { text-align: center; margin: 0; padding: 0; }" +
                "img { max-width: 100%; height: auto; display: block; margin: 0 auto; }" +
                "</style>" +
                "</head>" +
                "<body>" +
                "<img src='" + imageUrl + "' alt='TEST' />" +
                "<p style='font-size: 20px; color: orange;'>!!CLICK HERE!!</p>" +
                "</body>" +
                "</html>";

        return new ByteArrayInputStream(blockedPageHtml.getBytes());
    }



    // Add the resolveRedirect method
    private String resolveRedirect(String url) {
        try {
            OkHttpClient client = new OkHttpClient.Builder()
                    .followRedirects(true)
                    .followSslRedirects(true)
                    .build();

            Request request = new Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0") // Mimic browser user agent
                    .build();

            Response response = client.newCall(request).execute();
            if (response.isSuccessful() || response.isRedirect()) {
                return response.request().url().toString(); // Final URL after redirects
            } else if (response.code() == 403 || response.code() == 401) {
                // Refresh token for expired links
                return mainActivity.refreshToken(url);
            }
        } catch (Exception e) {
            Log.e("RedirectError", "Failed to resolve redirect: " + e.getMessage());
        }
        return url; // Return original URL if resolution fails
    }


    @Override
    public void onPageStarted(WebView view, String url, Bitmap favicon) {
        super.onPageStarted(view, url, favicon);
        mainActivity.swipeRefreshLayout.setRefreshing(true);

        // Clear previous links when a new page starts loading
        mainActivity.clearCapturedLinks();
    }

    @Override
    public void onPageFinished(WebView view, String url) {
        super.onPageFinished(view, url);
        mainActivity.swipeRefreshLayout.setRefreshing(false);

        MainActivity.addedDomains.clear();
        // Inject JavaScript to capture dynamically constructed video links and download links
        view.evaluateJavascript("(function() {" +
                "    function monitorLinks() {" +
                "        const videoLinks = new Set();" +
                "        function captureLinks() {" +

                "            document.querySelectorAll('video, source').forEach(video => {" +
                "                if (video.src) videoLinks.add(video.src);" +
                "            });" +

                "            document.querySelectorAll('a[href]').forEach(anchor => {" +
                "                if (anchor.href.includes('.mp4')) videoLinks.add(anchor.href);" +
                "            });" +
                "            return Array.from(videoLinks);" +
                "        }" +
                "        new MutationObserver(() => captureLinks()).observe(document.body, { childList: true, subtree: true });" +
                "        return captureLinks();" +
                "    }" +
                "    return monitorLinks();" +
                "})()", value -> {
            try {
                if (value != null && value.startsWith("[") && value.endsWith("]")) {
                    JSONArray videoLinks = new JSONArray(value);
                    synchronized (mainActivity.capturedVideoLinks) { // Thread-safe operation
                        for (int i = 0; i < videoLinks.length(); i++) {
                            String link = videoLinks.getString(i);
                            mainActivity.collectVideoLink(link);
                        }
                    }
                } else {
                    // Fallback to HTML parsing if no JavaScript links are captured
                    mainActivity.fetchVideoLinksFromHtml(url);
                }
            } catch (Exception e) {
                Log.e("JavaScriptError", "Error parsing video links: " + e.getMessage());
            }
        });
    }





}


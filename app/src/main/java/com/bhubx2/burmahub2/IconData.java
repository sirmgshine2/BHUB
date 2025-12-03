package com.bhubx2.burmahub2;

class IconData {
    private final String imageUrl;
    private final String webUrl;
    private final String packageName;

    public IconData(String imageUrl, String webUrl, String packageName) {
        this.imageUrl = imageUrl;
        this.webUrl = webUrl;
        this.packageName = packageName;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public String getWebUrl() {
        return webUrl;
    }

    public String getPackageName() {
        return packageName;
    }
}


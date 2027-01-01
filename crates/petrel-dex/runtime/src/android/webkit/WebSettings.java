// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

/** What an app wants for its pages. All of it is remembered, and the size of the text counts. */
public class WebSettings {
    public static final int LOAD_DEFAULT = -1, LOAD_NORMAL = 0, LOAD_CACHE_ELSE_NETWORK = 1, LOAD_NO_CACHE = 2,
        LOAD_CACHE_ONLY = 3, MIXED_CONTENT_ALWAYS_ALLOW = 0, MIXED_CONTENT_NEVER_ALLOW = 1,
        MIXED_CONTENT_COMPATIBILITY_MODE = 2, FORCE_DARK_OFF = 0, FORCE_DARK_AUTO = 1, FORCE_DARK_ON = 2, MENU_ITEM_NONE = 0,
        MENU_ITEM_SHARE = 1, MENU_ITEM_WEB_SEARCH = 2, MENU_ITEM_PROCESS_TEXT = 4;
    public enum LayoutAlgorithm { NORMAL, SINGLE_COLUMN, NARROW_COLUMNS, TEXT_AUTOSIZING }
    public enum TextSize { SMALLEST, SMALLER, NORMAL, LARGER, LARGEST }
    public enum ZoomDensity { FAR, MEDIUM, CLOSE }
    public enum RenderPriority { NORMAL, HIGH, LOW }
    public enum PluginState { ON, ON_DEMAND, OFF }
    private final WebView view;
    private int zoom = 100;
    WebSettings(WebView view) { this.view = view; setJavaScriptEnabled(false); setDefaultFontSize(16); setCacheMode(LOAD_DEFAULT); }
    public static String getDefaultUserAgent(android.content.Context context) { return "PetrelOS"; }
    public void setTextZoom(int percent) { zoom = percent; view.resize(); }
    public int getTextZoom() { return zoom; }
    public void setTextSize(TextSize size) { setTextZoom(new int[] {50, 75, 100, 150, 200}[size.ordinal()]); }
    public TextSize getTextSize() { return zoom <= 50 ? TextSize.SMALLEST : zoom <= 75 ? TextSize.SMALLER : zoom <= 100 ? TextSize.NORMAL : zoom <= 150 ? TextSize.LARGER : TextSize.LARGEST; }
    private boolean keptNavDump;
    private boolean keptMediaPlaybackRequiresUserGesture;
    private boolean keptBuiltInZoomControls;
    private boolean keptDisplayZoomControls;
    private boolean keptAllowFileAccess;
    private boolean keptAllowContentAccess;
    private boolean keptLoadWithOverviewMode;
    private boolean keptUseWebViewBackgroundForOverscrollBackground;
    private boolean keptSaveFormData;
    private boolean keptSavePassword;
    private boolean keptAcceptThirdPartyCookies;
    private boolean keptLightTouchEnabled;
    private boolean keptUseDoubleTree;
    private int keptUserAgent;
    private boolean keptUseWideViewPort;
    private String keptStandardFontFamily;
    private String keptFixedFontFamily;
    private String keptSansSerifFontFamily;
    private String keptSerifFontFamily;
    private String keptCursiveFontFamily;
    private String keptFantasyFontFamily;
    private int keptMinimumFontSize;
    private int keptMinimumLogicalFontSize;
    private int keptDefaultFontSize;
    private int keptDefaultFixedFontSize;
    private boolean keptLoadsImagesAutomatically;
    private boolean keptBlockNetworkImage;
    private boolean keptBlockNetworkLoads;
    private boolean keptJavaScriptEnabled;
    private boolean keptAllowUniversalAccessFromFileURLs;
    private boolean keptAllowFileAccessFromFileURLs;
    private boolean keptPluginsEnabled;
    private String keptPluginsPath;
    private String keptDatabasePath;
    private boolean keptDatabaseEnabled;
    private boolean keptDomStorageEnabled;
    private boolean keptJavaScriptCanOpenWindowsAutomatically;
    private String keptDefaultTextEncodingName;
    private String keptUserAgentString;
    private int keptCacheMode;
    private int keptMixedContentMode;
    private boolean keptVideoOverlayForEmbeddedEncryptedVideoEnabled;
    private boolean keptOffscreenPreRaster;
    private boolean keptSafeBrowsingEnabled;
    private int keptForceDark;
    private boolean keptAlgorithmicDarkeningAllowed;
    private int keptDisabledActionModeMenuItems;
    public void setNavDump(boolean a) { keptNavDump = a; }
    public boolean getNavDump() { return keptNavDump; }
    public void setSupportZoom(boolean a) {}
    public boolean supportZoom() { return false; }
    public void setMediaPlaybackRequiresUserGesture(boolean a) { keptMediaPlaybackRequiresUserGesture = a; }
    public boolean getMediaPlaybackRequiresUserGesture() { return keptMediaPlaybackRequiresUserGesture; }
    public void setBuiltInZoomControls(boolean a) { keptBuiltInZoomControls = a; }
    public boolean getBuiltInZoomControls() { return keptBuiltInZoomControls; }
    public void setDisplayZoomControls(boolean a) { keptDisplayZoomControls = a; }
    public boolean getDisplayZoomControls() { return keptDisplayZoomControls; }
    public void setAllowFileAccess(boolean a) { keptAllowFileAccess = a; }
    public boolean getAllowFileAccess() { return keptAllowFileAccess; }
    public void setAllowContentAccess(boolean a) { keptAllowContentAccess = a; }
    public boolean getAllowContentAccess() { return keptAllowContentAccess; }
    public void setLoadWithOverviewMode(boolean a) { keptLoadWithOverviewMode = a; }
    public boolean getLoadWithOverviewMode() { return keptLoadWithOverviewMode; }
    public void setEnableSmoothTransition(boolean a) {}
    public boolean enableSmoothTransition() { return false; }
    public void setUseWebViewBackgroundForOverscrollBackground(boolean a) { keptUseWebViewBackgroundForOverscrollBackground = a; }
    public boolean getUseWebViewBackgroundForOverscrollBackground() { return keptUseWebViewBackgroundForOverscrollBackground; }
    public void setSaveFormData(boolean a) { keptSaveFormData = a; }
    public boolean getSaveFormData() { return keptSaveFormData; }
    public void setSavePassword(boolean a) { keptSavePassword = a; }
    public boolean getSavePassword() { return keptSavePassword; }
    public void setAcceptThirdPartyCookies(boolean a) { keptAcceptThirdPartyCookies = a; }
    public boolean getAcceptThirdPartyCookies() { return keptAcceptThirdPartyCookies; }
    public void setDefaultZoom(android.webkit.WebSettings.ZoomDensity a) {}
    public android.webkit.WebSettings.ZoomDensity getDefaultZoom() { return null; }
    public void setLightTouchEnabled(boolean a) { keptLightTouchEnabled = a; }
    public boolean getLightTouchEnabled() { return keptLightTouchEnabled; }
    public void setUseDoubleTree(boolean a) { keptUseDoubleTree = a; }
    public boolean getUseDoubleTree() { return keptUseDoubleTree; }
    public void setUserAgent(int a) { keptUserAgent = a; }
    public int getUserAgent() { return keptUserAgent; }
    public void setUseWideViewPort(boolean a) { keptUseWideViewPort = a; }
    public boolean getUseWideViewPort() { return keptUseWideViewPort; }
    public void setSupportMultipleWindows(boolean a) {}
    public boolean supportMultipleWindows() { return false; }
    public void setLayoutAlgorithm(android.webkit.WebSettings.LayoutAlgorithm a) {}
    public android.webkit.WebSettings.LayoutAlgorithm getLayoutAlgorithm() { return null; }
    public void setStandardFontFamily(String a) { keptStandardFontFamily = a; }
    public String getStandardFontFamily() { return keptStandardFontFamily; }
    public void setFixedFontFamily(String a) { keptFixedFontFamily = a; }
    public String getFixedFontFamily() { return keptFixedFontFamily; }
    public void setSansSerifFontFamily(String a) { keptSansSerifFontFamily = a; }
    public String getSansSerifFontFamily() { return keptSansSerifFontFamily; }
    public void setSerifFontFamily(String a) { keptSerifFontFamily = a; }
    public String getSerifFontFamily() { return keptSerifFontFamily; }
    public void setCursiveFontFamily(String a) { keptCursiveFontFamily = a; }
    public String getCursiveFontFamily() { return keptCursiveFontFamily; }
    public void setFantasyFontFamily(String a) { keptFantasyFontFamily = a; }
    public String getFantasyFontFamily() { return keptFantasyFontFamily; }
    public void setMinimumFontSize(int a) { keptMinimumFontSize = a; }
    public int getMinimumFontSize() { return keptMinimumFontSize; }
    public void setMinimumLogicalFontSize(int a) { keptMinimumLogicalFontSize = a; }
    public int getMinimumLogicalFontSize() { return keptMinimumLogicalFontSize; }
    public void setDefaultFontSize(int a) { keptDefaultFontSize = a; }
    public int getDefaultFontSize() { return keptDefaultFontSize; }
    public void setDefaultFixedFontSize(int a) { keptDefaultFixedFontSize = a; }
    public int getDefaultFixedFontSize() { return keptDefaultFixedFontSize; }
    public void setLoadsImagesAutomatically(boolean a) { keptLoadsImagesAutomatically = a; }
    public boolean getLoadsImagesAutomatically() { return keptLoadsImagesAutomatically; }
    public void setBlockNetworkImage(boolean a) { keptBlockNetworkImage = a; }
    public boolean getBlockNetworkImage() { return keptBlockNetworkImage; }
    public void setBlockNetworkLoads(boolean a) { keptBlockNetworkLoads = a; }
    public boolean getBlockNetworkLoads() { return keptBlockNetworkLoads; }
    public void setJavaScriptEnabled(boolean a) { keptJavaScriptEnabled = a; }
    public void setAllowUniversalAccessFromFileURLs(boolean a) { keptAllowUniversalAccessFromFileURLs = a; }
    public void setAllowFileAccessFromFileURLs(boolean a) { keptAllowFileAccessFromFileURLs = a; }
    public void setPluginsEnabled(boolean a) { keptPluginsEnabled = a; }
    public void setPluginState(android.webkit.WebSettings.PluginState a) {}
    public void setPluginsPath(String a) { keptPluginsPath = a; }
    public void setDatabasePath(String a) { keptDatabasePath = a; }
    public void setGeolocationDatabasePath(String a) {}
    public void setAppCacheEnabled(boolean a) {}
    public void setAppCachePath(String a) {}
    public void setAppCacheMaxSize(long a) {}
    public void setDatabaseEnabled(boolean a) { keptDatabaseEnabled = a; }
    public void setDomStorageEnabled(boolean a) { keptDomStorageEnabled = a; }
    public boolean getDomStorageEnabled() { return keptDomStorageEnabled; }
    public String getDatabasePath() { return keptDatabasePath; }
    public boolean getDatabaseEnabled() { return keptDatabaseEnabled; }
    public void setGeolocationEnabled(boolean a) {}
    public boolean getJavaScriptEnabled() { return keptJavaScriptEnabled; }
    public boolean getAllowUniversalAccessFromFileURLs() { return keptAllowUniversalAccessFromFileURLs; }
    public boolean getAllowFileAccessFromFileURLs() { return keptAllowFileAccessFromFileURLs; }
    public boolean getPluginsEnabled() { return keptPluginsEnabled; }
    public android.webkit.WebSettings.PluginState getPluginState() { return null; }
    public String getPluginsPath() { return keptPluginsPath; }
    public void setJavaScriptCanOpenWindowsAutomatically(boolean a) { keptJavaScriptCanOpenWindowsAutomatically = a; }
    public boolean getJavaScriptCanOpenWindowsAutomatically() { return keptJavaScriptCanOpenWindowsAutomatically; }
    public void setDefaultTextEncodingName(String a) { keptDefaultTextEncodingName = a; }
    public String getDefaultTextEncodingName() { return keptDefaultTextEncodingName; }
    public void setUserAgentString(String a) { keptUserAgentString = a; }
    public String getUserAgentString() { return keptUserAgentString; }
    public void setNeedInitialFocus(boolean a) {}
    public void setRenderPriority(android.webkit.WebSettings.RenderPriority a) {}
    public void setCacheMode(int a) { keptCacheMode = a; }
    public int getCacheMode() { return keptCacheMode; }
    public void setMixedContentMode(int a) { keptMixedContentMode = a; }
    public int getMixedContentMode() { return keptMixedContentMode; }
    public void setVideoOverlayForEmbeddedEncryptedVideoEnabled(boolean a) { keptVideoOverlayForEmbeddedEncryptedVideoEnabled = a; }
    public boolean getVideoOverlayForEmbeddedEncryptedVideoEnabled() { return keptVideoOverlayForEmbeddedEncryptedVideoEnabled; }
    public void setOffscreenPreRaster(boolean a) { keptOffscreenPreRaster = a; }
    public boolean getOffscreenPreRaster() { return keptOffscreenPreRaster; }
    public void setSafeBrowsingEnabled(boolean a) { keptSafeBrowsingEnabled = a; }
    public boolean getSafeBrowsingEnabled() { return keptSafeBrowsingEnabled; }
    public void setForceDark(int a) { keptForceDark = a; }
    public int getForceDark() { return keptForceDark; }
    public void setAlgorithmicDarkeningAllowed(boolean a) { keptAlgorithmicDarkeningAllowed = a; }
    public boolean isAlgorithmicDarkeningAllowed() { return keptAlgorithmicDarkeningAllowed; }
    public void setDisabledActionModeMenuItems(int a) { keptDisabledActionModeMenuItems = a; }
    public int getDisabledActionModeMenuItems() { return keptDisabledActionModeMenuItems; }
}

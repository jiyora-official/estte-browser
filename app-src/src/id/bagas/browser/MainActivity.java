package id.bagas.browser;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.Dialog;
import android.app.DownloadManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.RippleDrawable;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ListView;
import android.hardware.biometrics.BiometricPrompt;
import android.os.CancellationSignal;
import android.util.Base64;
import android.view.MotionEvent;
import android.webkit.WebResourceResponse;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.TextWatcher;
import android.webkit.MimeTypeMap;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.SslErrorHandler;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Executors;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Estte Browser — browser umum Android sederhana dengan pengerasan keamanan:
 * HTTPS saja, sertifikat SSL bermasalah selalu dibatalkan, skema berbahaya
 * diblokir, unduhan minta konfirmasi, tanpa analytics/pelacakan.
 * Bookmark, riwayat, dan pengaturan hanya disimpan lokal di HP.
 */
public class MainActivity extends Activity {

    private static final String PREFS = "estte_prefs";
    private static final String KEY_SEARCH_ENGINE = "search_engine";
    private static final String KEY_BOOKMARKS = "bookmarks";
    private static final String KEY_HISTORY = "history";
    private static final String KEY_MANIFEST_URL = "update_manifest_url";
    private static final String DEFAULT_MANIFEST_URL =
            "https://raw.githubusercontent.com/jiyora-official/estte-browser/main/update.json";
    private static final String KEY_SKIPPED_VERSION = "update_skipped_version";
    private static final String KEY_LAST_UPDATE_CHECK = "update_last_check";
    private static final long UPDATE_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L;
    private static final int REQ_FILE_CHOOSER = 1001;
    private static final int REQ_EXPORT_BOOKMARKS = 1002;
    private static final int REQ_IMPORT_BOOKMARKS = 1003;
    private static final int REQ_VOICE_SEARCH = 1004;
    private static final int REQ_QR_SCAN = 1005;
    private static final String KEY_DOWNLOADS = "downloads";
    private static final String KEY_READING = "reading_list";
    private static final String KEY_JS_DISABLED = "js_disabled_domains";
    private static final String KEY_COOKIE_BLOCKED = "cookie_blocked_domains";
    private static final String KEY_TEXT_ZOOM = "text_zoom";
    private static final String KEY_HOMEPAGE = "homepage";
    private static final String KEY_THEME = "theme_mode";
    private static final String KEY_BLOCK_TRACKERS = "block_trackers";
    private static final String KEY_TABS = "saved_tabs";
    private static final String KEY_DESKTOP_DOMAINS = "desktop_domains";
    private static final String KEY_COOKIE_REMINDER = "cookie_reminder";
    private static final String KEY_LAST_COOKIE_REMINDER = "cookie_reminder_last";
    private static final long COOKIE_REMINDER_INTERVAL_MS = 30L * 24L * 60L * 60L * 1000L;
    private static final String DESKTOP_UA = "Mozilla/5.0 (X11; Linux x86_64) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36";

    private final List<Tab> tabs = new ArrayList<>();
    private int currentTab = -1;

    private FrameLayout webContainer;
    private ScrollView homeScroll;
    private EditText addressBar;
    private Button tabsButton;
    private SkewLoaderView pageLoader;
    private boolean pageLoading;
    private int loaderGeneration;
    private View splashOverlay;
    private boolean splashDismissed;
    private static boolean splashShownThisProcess = false;
    private ValueCallback<Uri[]> filePathCallback;
    private SharedPreferences prefs;        // global: mesin pencari, update
    private SharedPreferences profilePrefs; // per profil: bookmark, riwayat
    private Button profileButton;
    private TextView profileLabel;
    private LinearLayout toolbarView;
    private LinearLayout suggestionBox;
    private LinearLayout findBar;
    private EditText findInput;
    private TextView findCount;
    private EditText homeSearchBox;
    private boolean omniboxSubmitted;
    private final java.util.List<String[]> closedTabs = new ArrayList<>();
    private final Set<String> phishingAllowedHosts = new HashSet<>();
    private static boolean pinUnlockedThisProcess = false;
    // palet tema aktif (diisi applyThemePalette)
    private boolean darkTheme;
    private int colText, colSubText, colCard, colCardStroke, colFieldBg;
    private int colSheet, colDanger, colRipple;
    private FrameLayout rootFrame;
    private TextView toastView;
    private final Runnable hideToast = () -> {
        if (toastView != null) toastView.animate().alpha(0f).setDuration(220)
                .withEndAction(() -> {
                    if (toastView != null && toastView.getParent() != null)
                        ((ViewGroup) toastView.getParent()).removeView(toastView);
                    toastView = null;
                }).start();
    };
    private int[] colToolbar;
    // Audit v2.1: cegah panas/crash.
    private final java.util.Set<Dialog> openDialogs =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    private boolean blockTrackersCached = true;
    private boolean updateCheckInFlight;
    private int lastLoaderPercent = -1;
    private String lastHistoryUrl;
    private boolean powerSaver;
    // v2.4: mode aman pemulihan setelah crash beruntun + penjaga suffix
    // direktori data WebView (hanya boleh dipasang sekali per proses).
    private boolean safeMode;
    private static boolean dataSuffixApplied;
    private long lastRendererGoneMs;
    private int rendererGoneCount;
    private String cachedSuggestionRaw;
    private JSONArray[] cachedSuggestionSources;
    private final Runnable saveTabsRunnable = this::saveTabs;
    private final Runnable suggestionsRunnable = () -> {
        EditText box = addressBar != null && addressBar.hasFocus()
                ? addressBar : homeSearchBox;
        if (box != null && box.hasFocus()) updateSuggestions(box.getText().toString());
    };

    /** Nomor profil akun (1-5). Profil 1 = proses utama, data lama v1.0/v1.1. */
    protected int profileIndex() { return 1; }

    static final int MAX_PROFILES = 10;

    private static class Tab {
        WebView webView;
        String title = "Tab baru";
        boolean isHome = true;
        String pendingUrl;      // URL tab pulihan yang belum dimuat (lazy)
        String currentUrl;
        int blockedCount;
        boolean desktopApplied;
        String group = "";
        long lastUsedMs;
    }

    boolean isIncognito() { return profileIndex() == 0; }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        // Pencatat crash lokal dipasang sedini mungkin agar crash saat
        // onCreate pun tercatat (laporan tanpa URL/token/data pribadi).
        CrashLog.install(base, profileIndex());
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Isolasi profil: proses terpisah per profil (lihat manifest) +
        // direktori data WebView terpisah. Harus sebelum WebView/CookieManager
        // apa pun dibuat di proses ini. Profil 1 tanpa suffix agar cookies
        // dan login dari v1.0/v1.1 tetap dipakai.
        // PENTING: setDataDirectorySuffix hanya boleh dipanggil SEKALI
        // per proses. Proses profil tetap hidup setelah activity finish
        // (pindah profil) dan activity dibuat ulang saat recreate tema/
        // rotasi sistem; memanggilnya lagi melempar IllegalStateException
        // = force close saat kembali ke profil itu. Ini tersangka utama
        // force close yang masih dilaporkan setelah v2.3.
        if (!dataSuffixApplied && profileIndex() != 1
                && Build.VERSION.SDK_INT >= 28) {
            try {
                WebView.setDataDirectorySuffix(isIncognito() ? "samaran"
                        : "profil" + profileIndex());
            } catch (Throwable ignored) {
                // Suffix sudah terpasang di proses ini; lanjutkan saja.
            }
            dataSuffixApplied = true;
        }
        super.onCreate(savedInstanceState);
        // Mode aman pemulihan: dua crash dalam 10 menit -> pembukaan ini
        // mematikan fitur berat agar pengguna tetap bisa masuk/update.
        safeMode = CrashLog.consumeSafeMode(this);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE | Context.MODE_MULTI_PROCESS);
        profilePrefs = profileIndex() == 1 ? prefs
                : getSharedPreferences(PREFS + (isIncognito() ? "_samaran"
                        : "_profil" + profileIndex()), MODE_PRIVATE);
        blockTrackersCached = prefs.getBoolean(KEY_BLOCK_TRACKERS, true);
        powerSaver = safeMode || isPowerSaverNow();
        purgeSensitiveHistory();
        applyThemePalette();
        if (getIntent() != null && getIntent().getBooleanExtra("pin_verified", false)) {
            pinUnlockedThisProcess = true;
        }
        if (isIncognito() && savedInstanceState == null) clearIncognitoData();
        touchProfileLastUsed();

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(darkTheme ? Color.rgb(24, 25, 30) : Color.WHITE);

        // Toolbar ramping ala Chrome: profil | pil alamat | jumlah tab | menu.
        LinearLayout toolbar = new LinearLayout(this);
        toolbarView = toolbar;
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(6), dp(6), dp(6), dp(6));
        GradientDrawable toolbarBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, colToolbar);
        toolbar.setBackground(toolbarBg);
        toolbar.setElevation(dp(3));

        addressBar = new EditText(this);
        addressBar.setHint("Cari atau ketik alamat web");
        addressBar.setTextSize(15);
        addressBar.setTextColor(colText);
        addressBar.setHintTextColor(darkTheme ? Color.rgb(170, 164, 186)
                : Color.rgb(120, 110, 100));
        addressBar.setBackgroundColor(Color.TRANSPARENT);
        addressBar.setPadding(dp(2), dp(8), dp(12), dp(8));
        addressBar.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        setupOmnibox(addressBar, true);

        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setColor(colFieldBg);
        pillBg.setCornerRadius(dp(24));
        pillBg.setStroke(dp(1), colCardStroke);
        pill.setBackground(pillBg);
        pill.setElevation(dp(2));
        IconView lockIcon = new IconView(this, "lock", colSubText);
        lockIcon.setLayoutParams(new LinearLayout.LayoutParams(dp(30), dp(30)));
        lockIcon.setPadding(dp(9), dp(7), dp(1), dp(7));
        pill.addView(lockIcon);
        pill.addView(addressBar);
        // Ketuk di mana saja pada pil alamat: fokus + keyboard + pilih semua.
        pill.setOnClickListener(v -> focusOmnibox(addressBar));
        lockIcon.setOnClickListener(v -> focusOmnibox(addressBar));
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        pillLp.setMargins(dp(6), 0, dp(6), 0);
        pill.setLayoutParams(pillLp);

        tabsButton = toolButton("1");
        tabsButton.setTextSize(14);
        GradientDrawable tabsBg = new GradientDrawable();
        tabsBg.setColor(Color.TRANSPARENT);
        tabsBg.setCornerRadius(dp(10));
        tabsBg.setStroke(dp(1), colSubText);
        tabsButton.setBackground(tabsBg);
        LinearLayout.LayoutParams tabsLp = new LinearLayout.LayoutParams(dp(34), dp(34));
        tabsLp.setMargins(dp(2), 0, dp(2), 0);
        tabsButton.setLayoutParams(tabsLp);
        tabsButton.setOnClickListener(v -> showTabList());
        View menuBtn = iconToolButton("dots", colText);
        menuBtn.setContentDescription("Menu");
        menuBtn.setOnClickListener(v -> showMenu());

        profileButton = toolButton(profileShortLabel());
        profileButton.setTextSize(13);
        profileButton.setOnClickListener(v -> showProfilePicker());
        styleProfileButton();
        toolbar.addView(profileButton);
        toolbar.addView(pill);
        toolbar.addView(tabsButton);
        toolbar.addView(menuBtn);
        root.addView(toolbar);

        // Saran lokal (riwayat + bookmark profil aktif) saat mengetik.
        suggestionBox = new LinearLayout(this);
        suggestionBox.setOrientation(LinearLayout.VERTICAL);
        suggestionBox.setBackground(roundedBg(colSheet, 18, colCardStroke));
        suggestionBox.setElevation(dp(8));
        suggestionBox.setPadding(dp(4), dp(4), dp(4), dp(4));
        suggestionBox.setVisibility(View.GONE);
        // Panel saran adalah overlay di rootFrame (ditambahkan di bawah),
        // BUKAN bagian aliran layout root: dulu panel mendorong halaman
        // awal ke bawah dan memaksa relayout + render ulang background
        // layar penuh setiap fokus/ketikan (panas + panel menutupi layar).

        // Bilah cari di halaman ala Chrome.
        findBar = buildFindBar();
        findBar.setVisibility(View.GONE);
        root.addView(findBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // SATU-SATUNYA indikator loading halaman/pull-to-refresh/unduhan:
        // bilah SkewLoader ramping lebar penuh menempel di bawah toolbar,
        // tanpa teks. Dulu ada dua view (progres + refresh berteks besar)
        // yang bisa tampil bertumpuk seperti tangkapan layar pengguna.
        pageLoader = new SkewLoaderView(this);
        pageLoader.setDark(darkTheme);
        pageLoader.setShowText(false);
        pageLoader.setFullWidth(true);
        pageLoader.setBarHeightDp(5);
        pageLoader.setPowerSaver(powerSaver);
        pageLoader.setVisibility(View.GONE);
        root.addView(pageLoader, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(8)));

        FrameLayout stack = new FrameLayout(this);
        webContainer = new FrameLayout(this);
        stack.addView(webContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        homeScroll = buildHomeView();
        stack.addView(homeScroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(stack, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        FrameLayout frame = new FrameLayout(this);
        rootFrame = frame;
        frame.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams suggestionLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        suggestionLp.gravity = Gravity.TOP;
        suggestionLp.setMargins(dp(8), dp(62), dp(8), 0);
        frame.addView(suggestionBox, suggestionLp);
        setContentView(frame);
        restoreTabsOrNew();
        refreshProfileUi();
        handleViewIntent(getIntent());
        // Layar loading SkewLoader hanya pada cold start proses profil ini:
        // tidak berulang saat pindah profil dalam sesi yang sama, tidak
        // tampil lagi saat kembali dari latar belakang atau recreate tema.
        boolean coldStart = savedInstanceState == null && !splashShownThisProcess;
        if (coldStart) {
            splashShownThisProcess = true;
            showSplash(frame);
        } else {
            afterSplash();
        }
    }

    // ---------- Layar loading SkewLoader ----------

    private void showSplash(FrameLayout frame) {
        final SkewSplashView splash = new SkewSplashView(this, darkTheme);
        splash.setPowerSaver(powerSaver);
        splashOverlay = splash;
        frame.addView(splash, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        float animScale = 1f;
        try {
            animScale = android.provider.Settings.Global.getFloat(
                    getContentResolver(),
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        } catch (Exception ignored) { }
        // Animasi sistem mati: statis singkat. Normal: minimal ~900 ms
        // agar animasi terlihat, memudar masuk, tidak menahan >2 detik.
        final long showMs = (animScale == 0f || powerSaver) ? 350 : 1150;
        splash.setOnClickListener(v -> dismissSplash(frame, splash));
        splash.postDelayed(() -> dismissSplash(frame, splash), showMs);
    }

    private void dismissSplash(FrameLayout frame, View splash) {
        if (splashDismissed) return;
        splashDismissed = true;
        splash.animate().alpha(0f).setDuration(260)
                .withEndAction(() -> {
                    frame.removeView(splash);
                    if (splashOverlay == splash) splashOverlay = null;
                }).start();
        afterSplash();
    }

    /** Dialog awal (update, pengingat cookies, kunci PIN) setelah splash. */
    private void afterSplash() {
        if (safeMode) showSafeModeNotice();
        if (profileIndex() == 1) {
            maybeAutoCheckUpdate();
            if (!safeMode) maybeCookieReminder();
        }
        maybeShowPinLock();
    }

    /** Pemberitahuan mode aman pemulihan setelah crash beruntun. */
    private void showSafeModeNotice() {
        dialog().setTitle("Mode aman pemulihan")
                .setMessage("Estte Browser terdeteksi menutup sendiri dua kali "
                        + "dalam waktu singkat, jadi pembukaan ini memakai "
                        + "mode aman: animasi dan background dimatikan, tab "
                        + "tersimpan tidak dimuat otomatis, dan hanya tab "
                        + "aktif yang hidup. Tab Anda tetap tersimpan; ketuk "
                        + "Muat ulang atau buka tab untuk memuatnya.\n\n"
                        + "Bila masih menutup sendiri, buka Pengaturan, "
                        + "Laporan crash terakhir, lalu kirim isinya untuk "
                        + "diagnosis.")
                .setPositiveButton("Mengerti", null)
                .setNeutralButton("Cek update", (d, w) -> checkUpdate(true))
                .setNegativeButton("Lihat laporan", (d, w) -> showCrashReport())
                .show();
    }

    // ---------- Tema terang/gelap elegan ----------

    private void applyThemePalette() {
        String mode = prefs.getString(KEY_THEME, "system");
        boolean systemDark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        darkTheme = "dark".equals(mode) || ("system".equals(mode) && systemDark);
        if (darkTheme) {
            colText = Color.rgb(240, 241, 244);
            colSubText = Color.rgb(178, 184, 196);
            colCard = Color.argb(238, 38, 40, 46);
            colCardStroke = Color.argb(90, 190, 198, 214);
            colFieldBg = Color.argb(248, 44, 46, 52);
            colSheet = Color.rgb(30, 31, 36);
            colDanger = Color.rgb(255, 138, 128);
            colRipple = Color.argb(42, 210, 218, 232);
            colToolbar = new int[]{Color.rgb(34, 35, 40), Color.rgb(27, 28, 33)};
        } else {
            colText = Color.rgb(32, 34, 38);
            colSubText = Color.rgb(102, 110, 122);
            colCard = Color.argb(242, 255, 255, 255);
            colCardStroke = Color.argb(72, 148, 158, 176);
            colFieldBg = Color.argb(250, 255, 255, 255);
            colSheet = Color.rgb(255, 255, 255);
            colDanger = Color.rgb(178, 44, 38);
            colRipple = Color.argb(34, 120, 132, 152);
            colToolbar = new int[]{Color.rgb(255, 255, 255), Color.rgb(246, 247, 249)};
        }
    }

    private AlertDialog.Builder dialog() {
        return new ModernBuilder();
    }

    /** Builder dialog modern: kartu membulat besar, bayangan lembut,
     *  tombol pil, daftar lega — sama di semua dialog aplikasi. */
    private class ModernBuilder extends AlertDialog.Builder {
        ModernBuilder() {
            super(MainActivity.this, darkTheme
                    ? android.R.style.Theme_Material_Dialog_Alert
                    : android.R.style.Theme_Material_Light_Dialog_Alert);
        }
        @Override public AlertDialog create() {
            AlertDialog d = super.create();
            openDialogs.add(d);
            d.setOnShowListener(x -> styleDialog(d));
            d.setOnDismissListener(x -> openDialogs.remove(d));
            return d;
        }
        @Override public AlertDialog show() {
            AlertDialog d = create();
            // Dialog setelah activity selesai adalah penyebab force close
            // (BadTokenException) yang umum; lewati dengan aman.
            if (!isFinishing() && !isDestroyed()) {
                try { d.show(); } catch (Exception ignored) { }
            }
            return d;
        }
    }

    private GradientDrawable roundedBg(int color, int radiusDp, int strokeColor) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) bg.setStroke(dp(1), strokeColor);
        return bg;
    }

    private RippleDrawable rippleBg(int radiusDp) {
        GradientDrawable content = roundedBg(Color.TRANSPARENT, radiusDp, 0);
        return new RippleDrawable(ColorStateList.valueOf(colRipple), content, content);
    }

    private boolean animationsEnabled() {
        if (powerSaver || safeMode) return false;
        try {
            return android.provider.Settings.Global.getFloat(getContentResolver(),
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f;
        } catch (Exception e) { return true; }
    }

    private void styleDialog(AlertDialog d) {
        try {
            Window w = d.getWindow();
            if (w != null) {
                GradientDrawable bg = new GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        darkTheme ? new int[]{Color.rgb(38, 40, 46), Color.rgb(29, 30, 35)}
                                : new int[]{Color.WHITE, Color.rgb(245, 246, 248)});
                bg.setCornerRadius(dp(28));
                bg.setStroke(dp(1), colCardStroke);
                w.setBackgroundDrawable(bg);
                w.setDimAmount(0.45f);
                int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.92f);
                w.setLayout(Math.min(width, dp(560)),
                        WindowManager.LayoutParams.WRAP_CONTENT);
                if (animationsEnabled()) {
                    View decor = w.getDecorView();
                    decor.setAlpha(0f);
                    decor.setTranslationY(dp(14));
                    decor.animate().alpha(1f).translationY(0).setDuration(220).start();
                }
            }
            int accent = profileColor(profileIndex());
            Button pos = d.getButton(AlertDialog.BUTTON_POSITIVE);
            if (pos != null) stylePillButton(pos, true, accent);
            Button neg = d.getButton(AlertDialog.BUTTON_NEGATIVE);
            if (neg != null) stylePillButton(neg, false, accent);
            Button neu = d.getButton(AlertDialog.BUTTON_NEUTRAL);
            if (neu != null) stylePillButton(neu, false, accent);
            View title = d.findViewById(getResources().getIdentifier(
                    "alertTitle", "id", "android"));
            if (title instanceof TextView) {
                TextView tv = (TextView) title;
                tv.setTextColor(colText);
                tv.setTextSize(19);
                tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            }
            View msg = d.findViewById(android.R.id.message);
            if (msg instanceof TextView) {
                ((TextView) msg).setTextColor(colSubText);
                ((TextView) msg).setTextSize(15);
                ((TextView) msg).setLineSpacing(dp(2), 1.12f);
            }
            View list = d.findViewById(android.R.id.list);
            if (list instanceof ListView) {
                ListView lv = (ListView) list;
                lv.setDivider(new android.graphics.drawable.ColorDrawable(colCardStroke));
                lv.setDividerHeight(dp(1));
                lv.setSelector(rippleBg(14));
                lv.setPadding(dp(8), dp(6), dp(8), dp(6));
                lv.setClipToPadding(false);
            }
        } catch (Exception ignored) { }
    }

    private void stylePillButton(Button b, boolean filled, int accent) {
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setPadding(dp(18), dp(10), dp(18), dp(10));
        GradientDrawable bg = roundedBg(filled ? accent : Color.TRANSPARENT, 22,
                filled ? 0 : colCardStroke);
        b.setBackground(new RippleDrawable(
                ColorStateList.valueOf(filled ? Color.argb(60, 255, 255, 255) : colRipple),
                bg, bg));
        b.setTextColor(filled ? Color.WHITE : colText);
        b.setElevation(filled ? dp(2) : 0);
    }

    /** Tombol ikon vektor bundar dengan ripple, pengganti tombol emoji. */
    private View iconToolButton(String icon, int color) {
        IconView v = new IconView(this, icon, color);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        v.setPadding(dp(9), dp(9), dp(9), dp(9));
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(Color.TRANSPARENT);
        v.setBackground(new RippleDrawable(
                ColorStateList.valueOf(colRipple), circle, circle));
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    /** Keadaan kosong elegan: ikon vektor besar, judul, keterangan. */
    private LinearLayout emptyState(String icon, String title, String subtitle) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(28), dp(34), dp(28), dp(34));
        FrameLayout ring = new FrameLayout(this);
        GradientDrawable ringBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                darkTheme ? new int[]{Color.rgb(58, 50, 82), Color.rgb(44, 46, 78)}
                        : new int[]{Color.rgb(250, 238, 218), Color.rgb(228, 228, 246)});
        ringBg.setShape(GradientDrawable.OVAL);
        ring.setBackground(ringBg);
        ring.setElevation(dp(2));
        IconView iv = new IconView(this, icon, profileColor(profileIndex()));
        iv.setPadding(dp(20), dp(20), dp(20), dp(20));
        ring.addView(iv, new FrameLayout.LayoutParams(dp(84), dp(84)));
        box.addView(ring);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(17);
        t.setTextColor(colText);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(16), 0, dp(5));
        box.addView(t);
        TextView st = new TextView(this);
        st.setText(subtitle);
        st.setTextSize(14);
        st.setTextColor(colSubText);
        st.setGravity(Gravity.CENTER);
        st.setLineSpacing(dp(2), 1.12f);
        box.addView(st);
        return box;
    }

    /** Snackbar pil elegan di dalam aplikasi, pengganti toast jadul. */
    private void showToast(String message, boolean longDuration) {
        if (isFinishing() || isDestroyed()) return;
        if (rootFrame == null) {
            Toast.makeText(this, message,
                    longDuration ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT).show();
            return;
        }
        if (toastView != null && toastView.getParent() != null) {
            rootFrame.removeCallbacks(hideToast);
            ((ViewGroup) toastView.getParent()).removeView(toastView);
        }
        TextView tv = new TextView(this);
        tv.setText(message);
        tv.setTextSize(14.5f);
        tv.setTextColor(darkTheme ? Color.rgb(240, 236, 248) : Color.rgb(255, 252, 246));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(20), dp(12), dp(20), dp(12));
        tv.setBackground(roundedBg(darkTheme ? Color.rgb(64, 56, 92)
                : Color.rgb(52, 44, 58), 24, 0));
        tv.setElevation(dp(8));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.setMargins(dp(24), 0, dp(24), dp(34));
        tv.setLayoutParams(lp);
        toastView = tv;
        rootFrame.addView(tv);
        if (animationsEnabled()) {
            tv.setAlpha(0f);
            tv.setTranslationY(dp(16));
            tv.animate().alpha(1f).translationY(0).setDuration(240).start();
        }
        rootFrame.postDelayed(hideToast, longDuration ? 4200 : 2400);
    }

    private void showThemePicker() {
        final String[] names = {"Terang", "Gelap", "Ikuti sistem"};
        final String[] values = {"light", "dark", "system"};
        String cur = prefs.getString(KEY_THEME, "system");
        int checked = 2;
        for (int i = 0; i < values.length; i++) if (values[i].equals(cur)) checked = i;
        dialog().setTitle("Tema")
                .setSingleChoiceItems(names, checked, (d, which) -> {
                    prefs.edit().putString(KEY_THEME, values[which]).apply();
                    d.dismiss();
                    saveTabs();
                    recreate();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    // ---------- Halaman awal ----------


    private ScrollView buildHomeView() {
        LinearLayout home = new LinearLayout(this);
        home.setOrientation(LinearLayout.VERTICAL);
        home.setGravity(Gravity.CENTER_HORIZONTAL);
        home.setPadding(dp(24), dp(36), dp(24), dp(24));

        // Logo Estte di tengah atas, ala halaman tab baru Chrome.
        android.widget.ImageView logo = new android.widget.ImageView(this);
        try {
            logo.setImageResource(R.mipmap.ic_launcher);
        } catch (Exception ignored) { }
        FrameLayout logoCard = new FrameLayout(this);
        GradientDrawable logoBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                darkTheme ? new int[]{Color.rgb(48, 50, 57), Color.rgb(36, 37, 43)}
                        : new int[]{Color.WHITE, Color.rgb(242, 243, 246)});
        logoBg.setCornerRadius(dp(30));
        logoBg.setStroke(dp(1), colCardStroke);
        logoCard.setBackground(logoBg);
        logoCard.setElevation(dp(4));
        logo.setLayoutParams(new FrameLayout.LayoutParams(dp(84), dp(84)));
        logoCard.addView(logo);
        logoCard.setLayoutParams(new LinearLayout.LayoutParams(dp(104), dp(104)));
        logoCard.setPadding(dp(10), dp(10), dp(10), dp(10));
        home.addView(logoCard);

        TextView title = new TextView(this);
        title.setText(isIncognito() ? "Mode samaran" : "Estte Browser");
        title.setTextSize(27);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setLetterSpacing(0.01f);
        title.setTextColor(colText);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(10), 0, 0);
        home.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(isIncognito()
                ? "Riwayat tidak dicatat, sesi dihapus saat ditutup.\nBukan anonim: situs tetap melihat IP perangkat."
                : "Cari apa saja, dengan aman");
        subtitle.setTextSize(14);
        subtitle.setTextColor(colSubText);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dp(6), 0, dp(14));
        home.addView(subtitle);

        profileLabel = new TextView(this);
        profileLabel.setTextSize(15);
        profileLabel.setGravity(Gravity.CENTER);
        profileLabel.setPadding(dp(14), dp(7), dp(14), dp(7));
        LinearLayout.LayoutParams profileLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        profileLp.setMargins(0, 0, 0, dp(20));
        profileLabel.setLayoutParams(profileLp);
        profileLabel.setOnClickListener(v -> showProfilePicker());
        home.addView(profileLabel);
        styleProfileLabel();

        // Kotak pencarian pil besar dengan bayangan lembut.
        LinearLayout searchPill = new LinearLayout(this);
        searchPill.setOrientation(LinearLayout.HORIZONTAL);
        searchPill.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable searchBg = new GradientDrawable();
        searchBg.setColor(colFieldBg);
        searchBg.setCornerRadius(dp(28));
        searchBg.setStroke(dp(1), colCardStroke);
        searchPill.setBackground(searchBg);
        searchPill.setElevation(dp(3));
        IconView searchIcon = new IconView(this, "search", colSubText);
        searchIcon.setLayoutParams(new LinearLayout.LayoutParams(dp(46), dp(46)));
        searchIcon.setPadding(dp(17), dp(13), dp(5), dp(13));
        searchPill.addView(searchIcon);
        final EditText searchBox = new EditText(this);
        homeSearchBox = searchBox;
        searchBox.setHint("Telusuri web atau ketik alamat");
        searchBox.setTextSize(17);
        searchBox.setPadding(dp(6), dp(15), dp(18), dp(15));
        searchBox.setTextColor(colText);
        searchBox.setHintTextColor(darkTheme ? Color.rgb(170, 164, 186)
                : Color.rgb(120, 110, 100));
        searchBox.setBackgroundColor(Color.TRANSPARENT);
        searchBox.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        setupOmnibox(searchBox, false);
        searchPill.addView(searchBox);
        searchPill.setOnClickListener(v -> focusOmnibox(searchBox));
        searchIcon.setOnClickListener(v -> focusOmnibox(searchBox));
        searchPill.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        home.addView(searchPill);

        // Pintasan lingkaran ikon + label, ala Chrome.
        LinearLayout shortcuts = new LinearLayout(this);
        shortcuts.setOrientation(LinearLayout.HORIZONTAL);
        shortcuts.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scLp.setMargins(0, dp(30), 0, 0);
        shortcuts.setLayoutParams(scLp);
        shortcuts.addView(shortcutCircle("G", null, "Google", "https://www.google.com/",
                Color.rgb(66, 133, 244)));
        shortcuts.addView(shortcutCircle(null, "play", "YouTube", "https://www.youtube.com/",
                Color.rgb(204, 0, 0)));
        shortcuts.addView(shortcutCircle("W", null, "Wikipedia", "https://id.wikipedia.org/",
                Color.rgb(90, 90, 100)));
        shortcuts.addView(shortcutCircle(null, "newspaper", "Berita", "https://www.kompas.com/",
                Color.rgb(0, 121, 107)));
        home.addView(shortcuts);

        TextView hint = new TextView(this);
        hint.setText(isIncognito()
                ? "Ketuk menu titik tiga, lalu Akhiri sesi samaran untuk menghapus semua data sesi ini."
                : "Login sekali di profil ini, sesi tersimpan aman di HP ini.\n"
                + "Profil lain punya akun dan cookies sendiri, tidak saling terhubung.\n"
                + "Ketuk label profil untuk berpindah akun.");
        hint.setTextSize(13);
        hint.setTextColor(colSubText);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(30), 0, 0);
        home.addView(hint);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(makeElegantBackground());
        scroll.addView(home);
        return scroll;
    }

    private LinearLayout shortcutCircle(String glyph, String icon, String label,
            final String url, int color) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout circle = new FrameLayout(this);
        int lighter = Color.rgb(
                Math.min(255, Color.red(color) + 46),
                Math.min(255, Color.green(color) + 46),
                Math.min(255, Color.blue(color) + 46));
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{lighter, color});
        bg.setShape(GradientDrawable.OVAL);
        circle.setBackground(new RippleDrawable(
                ColorStateList.valueOf(Color.argb(70, 255, 255, 255)), bg, bg));
        circle.setElevation(dp(3));
        circle.setLayoutParams(new LinearLayout.LayoutParams(dp(60), dp(60)));
        circle.setClickable(true);
        circle.setFocusable(true);
        circle.setContentDescription(label);
        if (icon != null) {
            IconView iv = new IconView(this, icon, Color.WHITE);
            iv.setPadding(dp(17), dp(17), dp(17), dp(17));
            circle.addView(iv, new FrameLayout.LayoutParams(dp(60), dp(60)));
        } else {
            TextView letter = new TextView(this);
            letter.setText(glyph);
            letter.setTextSize(21);
            letter.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            letter.setTextColor(Color.WHITE);
            letter.setGravity(Gravity.CENTER);
            circle.addView(letter, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }
        circle.setOnClickListener(v -> navigate(url));
        col.addView(circle);
        TextView name = new TextView(this);
        name.setText(label);
        name.setTextSize(13);
        name.setTextColor(colText);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, dp(8), 0, 0);
        col.addView(name);
        return col;
    }


    /**
     * Latar elegan v2.0: putih bersih dengan gelombang lengkung abu
     * sangat lembut di sudut kiri atas dan kanan bawah, garis lengkung
     * tipis, dan titik halftone memudar di dua sudut lainnya — digambar
     * programatis (ElegantBackground), bukan gambar. Dipakai halaman
     * awal, pengalih tab, dan mode baca; WebView tetap bersih.
     */
    private Drawable makeElegantBackground() {
        if (safeMode) {
            // Mode aman: latar polos tanpa bitmap/animasi sama sekali.
            return new android.graphics.drawable.ColorDrawable(
                    darkTheme ? Color.rgb(24, 25, 30) : Color.WHITE);
        }
        return new ElegantBackground(darkTheme,
                getResources().getDisplayMetrics().density);
    }

    private Button toolButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(16);
        b.setAllCaps(false);
        b.setMinWidth(dp(40));
        b.setMinimumWidth(dp(40));
        b.setPadding(dp(4), dp(6), dp(4), dp(6));
        b.setTextColor(colText);
        b.setBackgroundColor(Color.TRANSPARENT);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private Tab current() {
        if (currentTab < 0 || currentTab >= tabs.size()) return null;
        return tabs.get(currentTab);
    }


    // ---------- Profil akun (multi-akun terpisah) ----------

    private String profileShortLabel() {
        return isIncognito() ? "S" : "P" + profileIndex();
    }

    // Warna aksen pembeda tiap profil.
    private static final int[] PROFILE_COLORS_DEFAULT = {
            Color.rgb(63, 72, 160), Color.rgb(204, 84, 40), Color.rgb(20, 140, 90),
            Color.rgb(150, 60, 160), Color.rgb(200, 150, 20), Color.rgb(30, 130, 180),
            Color.rgb(190, 50, 90), Color.rgb(90, 120, 40), Color.rgb(110, 80, 200),
            Color.rgb(160, 100, 50)};
    private static final int[] COLOR_PALETTE = {
            Color.rgb(63, 72, 160), Color.rgb(204, 84, 40), Color.rgb(20, 140, 90),
            Color.rgb(150, 60, 160), Color.rgb(200, 150, 20), Color.rgb(30, 130, 180),
            Color.rgb(190, 50, 90), Color.rgb(90, 120, 40), Color.rgb(110, 80, 200),
            Color.rgb(160, 100, 50), Color.rgb(40, 40, 46), Color.rgb(0, 140, 140)};

    private File profileColorsFile() { return new File(getFilesDir(), "profile-colors.txt"); }

    private int[] cachedProfileColors;
    private long cachedProfileColorsMtime = -1;
    private String[] cachedProfileNames;
    private long cachedProfileNamesMtime = -1;

    private int[] loadProfileColors() {
        // Dipanggil sangat sering (menu, dialog, label): cache per mtime
        // berkas, jangan baca disk setiap panggilan.
        File cf = profileColorsFile();
        long mtime = cf.exists() ? cf.lastModified() : 0;
        if (cachedProfileColors != null && mtime == cachedProfileColorsMtime) {
            return cachedProfileColors.clone();
        }
        int[] colors = PROFILE_COLORS_DEFAULT.clone();
        try {
            File f = cf;
            if (f.exists()) {
                BufferedReader r = new BufferedReader(new InputStreamReader(
                        new FileInputStream(f), "UTF-8"));
                String line; int i = 0;
                while ((line = r.readLine()) != null && i < MAX_PROFILES) {
                    try { colors[i] = Integer.parseInt(line.trim()); }
                    catch (Exception ignored) { }
                    i++;
                }
                r.close();
            }
        } catch (Exception ignored) { }
        cachedProfileColors = colors.clone();
        cachedProfileColorsMtime = mtime;
        return colors;
    }

    private int profileColor(int index) {
        if (index == 0) return Color.rgb(60, 58, 74); // samaran
        return loadProfileColors()[index - 1];
    }

    private void saveProfileColor(int index, int color) {
        int[] colors = loadProfileColors();
        colors[index - 1] = color;
        try {
            Writer w = new OutputStreamWriter(
                    new FileOutputStream(profileColorsFile()), "UTF-8");
            for (int c : colors) { w.write(String.valueOf(c)); w.write("\n"); }
            w.close();
        } catch (Exception ignored) { }
    }

    private void styleProfileButton() {
        if (profileButton == null) return;
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(profileColor(profileIndex()));
        profileButton.setBackground(bg);
        profileButton.setTextColor(Color.WHITE);
        profileButton.setText(profileShortLabel());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(40), dp(40));
        profileButton.setLayoutParams(lp);
        profileButton.setPadding(0, 0, 0, 0);
    }

    private void styleProfileLabel() {
        if (profileLabel == null) return;
        int c = profileColor(profileIndex());
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(colCard);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(2), c);
        profileLabel.setBackground(bg);
        profileLabel.setTextColor(colText);
        profileLabel.setText(isIncognito() ? "Mode samaran \u25BE"
                : "Profil aktif: " + profileName(profileIndex()) + " \u25BE");
    }

    private void showProfileColorPicker() {
        if (isIncognito()) {
            showToast("Mode samaran tidak punya warna profil", false);
            return;
        }
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(16), dp(12), dp(16), dp(12));
        final AlertDialog[] holder = new AlertDialog[1];
        LinearLayout row = null;
        for (int i = 0; i < COLOR_PALETTE.length; i++) {
            if (i % 4 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER);
                grid.addView(row);
            }
            final int color = COLOR_PALETTE[i];
            Button b = new Button(this);
            b.setText(color == profileColor(profileIndex()) ? "\u2713" : "");
            b.setTextColor(Color.WHITE);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(color);
            b.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(52), dp(52));
            lp.setMargins(dp(6), dp(6), dp(6), dp(6));
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> {
                saveProfileColor(profileIndex(), color);
                styleProfileButton();
                styleProfileLabel();
                dismissQuietly(holder[0]);
                showToast("Warna profil diperbarui", false);
            });
            row.addView(b);
        }
        holder[0] = dialog().setTitle("Warna " + profileName(profileIndex()))
                .setView(grid).setNegativeButton("Batal", null).show();
    }

    /** Nama profil disimpan di berkas biasa agar terbaca segar antarproses. */
    private File profileNamesFile() {
        return new File(getFilesDir(), "profile-names.txt");
    }

    private String[] loadProfileNames() {
        File nf = profileNamesFile();
        long mtime = nf.exists() ? nf.lastModified() : 0;
        if (cachedProfileNames != null && mtime == cachedProfileNamesMtime) {
            return cachedProfileNames.clone();
        }
        String[] names = new String[MAX_PROFILES];
        for (int i = 0; i < MAX_PROFILES; i++) names[i] = "Profil " + (i + 1);
        try {
            File f = nf;
            if (f.exists()) {
                BufferedReader r = new BufferedReader(new InputStreamReader(
                        new FileInputStream(f), "UTF-8"));
                String line;
                int i = 0;
                while ((line = r.readLine()) != null && i < MAX_PROFILES) {
                    if (!line.trim().isEmpty()) names[i] = line.trim();
                    i++;
                }
                r.close();
            }
        } catch (Exception ignored) {
        }
        cachedProfileNames = names.clone();
        cachedProfileNamesMtime = mtime;
        return names;
    }

    private String profileName(int index) {
        if (index == 0) return "Samaran";
        return loadProfileNames()[index - 1];
    }

    private void saveProfileName(int index, String name) {
        String[] names = loadProfileNames();
        names[index - 1] = name;
        try {
            Writer w = new OutputStreamWriter(
                    new FileOutputStream(profileNamesFile()), "UTF-8");
            for (String n : names) {
                w.write(n.replace("\n", " "));
                w.write("\n");
            }
            w.close();
        } catch (Exception ignored) {
        }
    }

    private void refreshProfileUi() {
        styleProfileButton();
        styleProfileLabel();
        setTitle("Estte Browser \u2014 " + profileName(profileIndex()));
    }

    private void showProfilePicker() {
        final String[] names = loadProfileNames();
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(8), dp(8), dp(8), dp(8));
        final AlertDialog[] holder = new AlertDialog[1];
        for (int i = 1; i <= MAX_PROFILES; i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(9), dp(10), dp(9));
            TextView dot = new TextView(this);
            GradientDrawable dotBg = new GradientDrawable();
            dotBg.setShape(GradientDrawable.OVAL);
            dotBg.setColor(profileColor(index));
            dot.setBackground(dotBg);
            dot.setLayoutParams(new LinearLayout.LayoutParams(dp(26), dp(26)));
            row.addView(dot);
            TextView label = new TextView(this);
            label.setText("  " + names[index - 1]
                    + (index == profileIndex() ? " (aktif)" : ""));
            label.setTextSize(16);
            label.setTextColor(colText);
            label.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(label);
            if (hasPin(index)) {
                IconView lock = new IconView(this, "lock", colSubText);
                lock.setLayoutParams(new LinearLayout.LayoutParams(dp(22), dp(22)));
                lock.setPadding(dp(3), dp(3), dp(3), dp(3));
                row.addView(lock);
            }
            row.setBackground(rippleBg(16));
            if (index == profileIndex()) {
                GradientDrawable sel = new GradientDrawable();
                sel.setColor(colCard);
                sel.setCornerRadius(dp(16));
                sel.setStroke(dp(1), profileColor(index));
                row.setBackground(sel);
            }
            row.setOnClickListener(v -> {
                dismissQuietly(holder[0]);
                switchProfile(index);
            });
            list.addView(row);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        holder[0] = dialog().setTitle("Pilih profil akun")
                .setView(scroll)
                .setNeutralButton("Ganti nama profil ini", (d, w) -> showRenameProfile())
                .setNegativeButton("Batal", null)
                .show();
    }

    private Class<?> profileActivityClass(int index) {
        switch (index) {
            case 0: return IncognitoActivity.class;
            case 2: return Profile2Activity.class;
            case 3: return Profile3Activity.class;
            case 4: return Profile4Activity.class;
            case 5: return Profile5Activity.class;
            case 6: return Profile6Activity.class;
            case 7: return Profile7Activity.class;
            case 8: return Profile8Activity.class;
            case 9: return Profile9Activity.class;
            case 10: return Profile10Activity.class;
            default: return MainActivity.class;
        }
    }

    private void switchProfile(int index) {
        if (index == profileIndex()) {
            showToast("Sudah di " + profileName(index), false);
            return;
        }
        final boolean[] pinVerified = {false};
        Runnable go = () -> {
            if (isFinishing() || isDestroyed()) return;
            saveTabs();
            Intent intent = new Intent(this, profileActivityClass(index));
            if (pinVerified[0]) intent.putExtra("pin_verified", true);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                startActivity(intent);
            } catch (Exception e) {
                // Profil tujuan gagal dibuka: tetap di profil ini,
                // jangan finish (dulu aplikasi bisa tertutup total).
                showToast("Gagal membuka " + profileName(index), true);
                return;
            }
            // Tutup profil lama: WebView/prosesnya tidak lagi hidup di
            // latar menjalankan JS/timer (penyebab panas). Tab tersimpan
            // dan dipulihkan saat profil ini dibuka lagi. Prosesnya
            // sendiri tetap hidup; suffix data WebView dijaga agar tidak
            // dipasang ulang saat profil ini dibuka lagi (lihat onCreate).
            finish();
        };
        if (index > 0 && hasPin(index)) {
            promptPin(index, "Buka " + profileName(index), () -> {
                pinVerified[0] = true;
                go.run();
            });
        } else {
            go.run();
        }
    }

    private void openIncognito() {
        if (isIncognito()) {
            newTab(true);
            return;
        }
        saveTabs();
        Intent intent = new Intent(this, IncognitoActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (Exception e) {
            showToast("Gagal membuka mode samaran", true);
            return;
        }
        finish();
    }

    private void showRenameProfile() {
        if (isIncognito()) {
            showToast("Mode samaran tidak punya nama profil", false);
            return;
        }
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(profileName(profileIndex()));
        input.setSelectAllOnFocus(true);
        input.setHint("Mis. Akun utama");
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(20), dp(8), dp(20), 0);
        wrap.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog()
                .setTitle("Nama profil " + profileIndex())
                .setView(wrap)
                .setPositiveButton("Simpan", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) name = "Profil " + profileIndex();
                    if (name.length() > 30) name = name.substring(0, 30);
                    saveProfileName(profileIndex(), name);
                    refreshProfileUi();
                    showToast("Nama profil: " + name, false);
                })
                .setNegativeButton("Batal", null)
                .show();
    }


    // ---------- Kunci PIN + biometrik per profil ----------
    // Kunci UI saja, bukan enkripsi data: PIN disimpan sebagai hash
    // PBKDF2 + salt acak, tidak pernah PIN mentah.

    private File profilePinsFile() { return new File(getFilesDir(), "profile-pins.txt"); }

    private String[] loadPinRecords() {
        String[] recs = new String[MAX_PROFILES];
        try {
            File f = profilePinsFile();
            if (f.exists()) {
                BufferedReader r = new BufferedReader(new InputStreamReader(
                        new FileInputStream(f), "UTF-8"));
                String line; int i = 0;
                while ((line = r.readLine()) != null && i < MAX_PROFILES) {
                    recs[i++] = line.trim();
                }
                r.close();
            }
        } catch (Exception ignored) { }
        return recs;
    }

    private boolean hasPin(int index) {
        if (index < 1 || index > MAX_PROFILES) return false;
        String rec = loadPinRecords()[index - 1];
        return rec != null && rec.contains(":");
    }

    private void savePinRecord(int index, String record) {
        String[] recs = loadPinRecords();
        recs[index - 1] = record == null ? "" : record;
        try {
            Writer w = new OutputStreamWriter(
                    new FileOutputStream(profilePinsFile()), "UTF-8");
            for (String r : recs) { w.write(r == null ? "" : r); w.write("\n"); }
            w.close();
        } catch (Exception ignored) { }
    }

    private byte[] pbkdf2(String pin, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, 100000, 256);
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).getEncoded();
    }

    private boolean verifyPin(int index, String pin) {
        try {
            String rec = loadPinRecords()[index - 1];
            if (rec == null || !rec.contains(":")) return false;
            String[] parts = rec.split(":");
            byte[] salt = Base64.decode(parts[0], Base64.NO_WRAP);
            byte[] expected = Base64.decode(parts[1], Base64.NO_WRAP);
            byte[] actual = pbkdf2(pin, salt);
            int diff = expected.length ^ actual.length;
            for (int i = 0; i < Math.min(expected.length, actual.length); i++) {
                diff |= expected[i] ^ actual[i];
            }
            return diff == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private void storePin(int index, String pin) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            String rec = Base64.encodeToString(salt, Base64.NO_WRAP) + ":"
                    + Base64.encodeToString(pbkdf2(pin, salt), Base64.NO_WRAP);
            savePinRecord(index, rec);
        } catch (Exception e) {
            showToast("Gagal menyimpan PIN", false);
        }
    }

    private EditText pinInput(String hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setGravity(Gravity.CENTER);
        input.setTextSize(20);
        return input;
    }

    private LinearLayout pinWrap(EditText input) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(28), dp(10), dp(28), 0);
        wrap.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    /** Minta PIN (atau biometrik) untuk profil; onSuccess dijalankan bila benar. */
    private void promptPin(final int index, String title, final Runnable onSuccess) {
        final EditText input = pinInput("PIN 4-6 digit");
        AlertDialog.Builder b = dialog().setTitle(title)
                .setMessage(profileName(index) + " terkunci. Masukkan PIN untuk membuka.")
                .setView(pinWrap(input))
                .setPositiveButton("Buka", (d, w) -> {
                    if (verifyPin(index, input.getText().toString())) {
                        onSuccess.run();
                    } else {
                        showToast("PIN salah", false);
                        promptPin(index, title, onSuccess);
                    }
                })
                .setNegativeButton("Batal", null);
        if (biometricAvailable()) {
            b.setNeutralButton("Biometrik", (d, w) ->
                    promptBiometric(index, onSuccess,
                            () -> promptPin(index, title, onSuccess)));
        }
        b.show();
    }

    /** Executor thread utama: tanpa thread baru yang bocor tiap prompt. */
    private java.util.concurrent.Executor mainExecutor() {
        final android.os.Handler handler =
                new android.os.Handler(android.os.Looper.getMainLooper());
        return handler::post;
    }

    private boolean biometricAvailable() {
        try {
            return getPackageManager().hasSystemFeature(
                    android.content.pm.PackageManager.FEATURE_FINGERPRINT)
                    || getPackageManager().hasSystemFeature(
                    android.content.pm.PackageManager.FEATURE_FACE)
                    || getPackageManager().hasSystemFeature(
                    android.content.pm.PackageManager.FEATURE_IRIS);
        } catch (Exception e) {
            return false;
        }
    }

    private void promptBiometric(final int index, final Runnable onSuccess,
            final Runnable onFallback) {
        try {
            BiometricPrompt prompt = new BiometricPrompt.Builder(this)
                    .setTitle("Buka " + profileName(index))
                    .setSubtitle("Gunakan biometrik untuk membuka profil")
                    .setNegativeButton("Pakai PIN",
                            mainExecutor(),
                            (d, w) -> runOnUiThread(onFallback))
                    .build();
            prompt.authenticate(new CancellationSignal(),
                    mainExecutor(),
                    new BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(
                                BiometricPrompt.AuthenticationResult result) {
                            runOnUiThread(() -> {
                                if (!isFinishing() && !isDestroyed()) {
                                    onSuccess.run();
                                }
                            });
                        }
                        @Override
                        public void onAuthenticationError(int errorCode, CharSequence err) {
                            runOnUiThread(() -> {
                                if (isFinishing() || isDestroyed()) return;
                                showToast("Biometrik gagal: " + err, false);
                                onFallback.run();
                            });
                        }
                    });
        } catch (Exception e) {
            onFallback.run();
        }
    }

    /** Saat profil terkunci dibuka sebagai proses baru, minta PIN dulu. */
    private void maybeShowPinLock() {
        if (isIncognito() || pinUnlockedThisProcess) return;
        if (!hasPin(profileIndex())) { pinUnlockedThisProcess = true; return; }
        final EditText input = pinInput("PIN 4-6 digit");
        AlertDialog.Builder b = dialog()
                .setTitle(profileName(profileIndex()) + " terkunci")
                .setMessage("Masukkan PIN untuk membuka profil ini.")
                .setView(pinWrap(input))
                .setPositiveButton("Buka", (d, w) -> {
                    if (verifyPin(profileIndex(), input.getText().toString())) {
                        pinUnlockedThisProcess = true;
                        showToast("Profil terbuka", false);
                    } else {
                        showToast("PIN salah", false);
                        maybeShowPinLock();
                    }
                })
                .setNegativeButton("Keluar", (d, w) -> finish());
        if (biometricAvailable()) {
            b.setNeutralButton("Biometrik", (d, w) -> promptBiometric(profileIndex(),
                    () -> {
                        pinUnlockedThisProcess = true;
                        showToast("Profil terbuka", false);
                    },
                    this::maybeShowPinLock));
        }
        AlertDialog dlg = b.create();
        dlg.setCancelable(false);
        dlg.setCanceledOnTouchOutside(false);
        if (!isFinishing() && !isDestroyed()) {
            try { dlg.show(); } catch (Exception ignored) { }
        }
    }

    private void showPinSettings() {
        if (isIncognito()) {
            showToast("Mode samaran tidak memakai PIN profil", false);
            return;
        }
        final int index = profileIndex();
        if (!hasPin(index)) {
            final EditText input = pinInput("PIN baru 4-6 digit");
            dialog().setTitle("Pasang PIN " + profileName(index))
                    .setMessage("PIN diminta setiap profil ini dibuka dari awal. "
                            + "Ini kunci tampilan, bukan enkripsi data. "
                            + "Jangan sampai lupa: PIN yang lupa tidak bisa dipulihkan "
                            + "dari dalam aplikasi.")
                    .setView(pinWrap(input))
                    .setPositiveButton("Pasang", (d, w) -> {
                        String pin = input.getText().toString();
                        if (!pin.matches("\\d{4,6}")) {
                            showToast("PIN harus 4-6 digit angka", true);
                            return;
                        }
                        storePin(index, pin);
                        pinUnlockedThisProcess = true;
                        showToast("PIN terpasang untuk " + profileName(index), false);
                    })
                    .setNegativeButton("Batal", null)
                    .show();
            return;
        }
        String[] items = {"Ganti PIN", "Hapus PIN"};
        dialog().setTitle("PIN " + profileName(index))
                .setItems(items, (d, which) -> {
                    final EditText oldInput = pinInput("PIN lama");
                    dialog().setTitle(items[which])
                            .setMessage("Masukkan PIN lama dulu.")
                            .setView(pinWrap(oldInput))
                            .setPositiveButton("Lanjut", (d2, w2) -> {
                                if (!verifyPin(index, oldInput.getText().toString())) {
                                    showToast("PIN lama salah", false);
                                    return;
                                }
                                if (which == 1) {
                                    savePinRecord(index, null);
                                    showToast("PIN dihapus", false);
                                } else {
                                    final EditText newInput = pinInput("PIN baru 4-6 digit");
                                    dialog().setTitle("Ganti PIN")
                                            .setView(pinWrap(newInput))
                                            .setPositiveButton("Simpan", (d3, w3) -> {
                                                String pin = newInput.getText().toString();
                                                if (!pin.matches("\\d{4,6}")) {
                                                    showToast("PIN harus 4-6 digit angka", true);
                                                    return;
                                                }
                                                storePin(index, pin);
                                                showToast("PIN diganti", false);
                                            })
                                            .setNegativeButton("Batal", null)
                                            .show();
                                }
                            })
                            .setNegativeButton("Batal", null)
                            .show();
                })
                .show();
    }

    // ---------- Terakhir dipakai + pengingat cookies ----------

    private File profileLastUsedFile() {
        return new File(getFilesDir(), "profile-lastused.txt");
    }

    private long[] loadProfileLastUsed() {
        long[] times = new long[MAX_PROFILES];
        try {
            File f = profileLastUsedFile();
            if (f.exists()) {
                BufferedReader r = new BufferedReader(new InputStreamReader(
                        new FileInputStream(f), "UTF-8"));
                String line; int i = 0;
                while ((line = r.readLine()) != null && i < MAX_PROFILES) {
                    try { times[i] = Long.parseLong(line.trim()); }
                    catch (Exception ignored) { }
                    i++;
                }
                r.close();
            }
        } catch (Exception ignored) { }
        return times;
    }

    private void touchProfileLastUsed() {
        if (isIncognito()) return;
        long[] times = loadProfileLastUsed();
        times[profileIndex() - 1] = System.currentTimeMillis();
        try {
            Writer w = new OutputStreamWriter(
                    new FileOutputStream(profileLastUsedFile()), "UTF-8");
            for (long t : times) { w.write(String.valueOf(t)); w.write("\n"); }
            w.close();
        } catch (Exception ignored) { }
    }

    private void maybeCookieReminder() {
        if (!prefs.getBoolean(KEY_COOKIE_REMINDER, true)) return;
        long now = System.currentTimeMillis();
        long last = prefs.getLong(KEY_LAST_COOKIE_REMINDER, 0L);
        if (last == 0L) {
            prefs.edit().putLong(KEY_LAST_COOKIE_REMINDER, now).apply();
            return;
        }
        if (now - last < COOKIE_REMINDER_INTERVAL_MS) return;
        long[] used = loadProfileLastUsed();
        StringBuilder stale = new StringBuilder();
        for (int i = 1; i <= MAX_PROFILES; i++) {
            if (used[i - 1] > 0 && now - used[i - 1] > COOKIE_REMINDER_INTERVAL_MS) {
                if (stale.length() > 0) stale.append(", ");
                stale.append(profileName(i));
            }
        }
        String msg = "Sudah sebulan sejak pengingat terakhir. Membersihkan cookies "
                + "profil yang jarang dipakai membuat sesi lama tidak menumpuk "
                + "(profil itu harus login ulang nanti)."
                + (stale.length() > 0
                        ? "\n\nProfil yang lama tidak dipakai: " + stale : "");
        dialog().setTitle("Pengingat bersihkan cookies")
                .setMessage(msg)
                .setPositiveButton("Bersihkan sekarang", (d, w) -> {
                    prefs.edit().putLong(KEY_LAST_COOKIE_REMINDER, now).apply();
                    showProfilePicker();
                    showToast("Pilih profil, lalu menu titik tiga, Hapus cookies & cache", true);
                })
                .setNeutralButton("Matikan pengingat", (d, w) ->
                        prefs.edit().putBoolean(KEY_COOKIE_REMINDER, false).apply())
                .setNegativeButton("Tunda sebulan", (d, w) ->
                        prefs.edit().putLong(KEY_LAST_COOKIE_REMINDER, now).apply())
                .show();
    }

    // ---------- Mode samaran ----------

    private void clearIncognitoData() {
        try {
            CookieManager cm = CookieManager.getInstance();
            cm.removeAllCookies(null);
            cm.flush();
            WebStorage.getInstance().deleteAllData();
        } catch (Exception ignored) { }
    }

    private void endIncognitoSession() {
        for (Tab t : tabs) {
            if (t.webView == null) continue;
            t.webView.clearCache(true);
            t.webView.clearHistory();
            t.webView.clearFormData();
        }
        clearIncognitoData();
        showToast("Sesi samaran diakhiri, data dihapus", false);
        finish();
    }

    // ---------- Mesin pencari ----------

    private String searchUrl(String query) {
        String engine = prefs.getString(KEY_SEARCH_ENGINE, "google");
        String base;
        if ("bing".equals(engine)) {
            base = "https://www.bing.com/search?q=";
        } else if ("duckduckgo".equals(engine)) {
            base = "https://duckduckgo.com/?q=";
        } else {
            base = "https://www.google.com/search?q=";
        }
        try {
            return base + URLEncoder.encode(query, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return base + query;
        }
    }

    private void showSearchEnginePicker() {
        final String[] names = {"Google", "Bing", "DuckDuckGo"};
        final String[] values = {"google", "bing", "duckduckgo"};
        String currentEngine = prefs.getString(KEY_SEARCH_ENGINE, "google");
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(currentEngine)) checked = i;
        }
        dialog()
                .setTitle("Mesin pencari")
                .setSingleChoiceItems(names, checked, (d, which) -> {
                    prefs.edit().putString(KEY_SEARCH_ENGINE, values[which]).apply();
                    showToast("Mesin pencari: " + names[which], false);
                    d.dismiss();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    // ---------- Bookmark & riwayat (lokal saja) ----------

    private JSONArray loadJsonArray(String key) {
        try {
            return new JSONArray(profilePrefs.getString(key, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void saveJsonArray(String key, JSONArray arr) {
        profilePrefs.edit().putString(key, arr.toString()).apply();
    }

    private void addBookmarkCurrent() {
        if (isIncognito()) {
            showToast("Mode samaran tidak menyimpan bookmark", false);
            return;
        }
        Tab t = current();
        if (t == null || t.isHome || t.webView == null || t.webView.getUrl() == null) {
            showToast("Buka halaman dulu untuk di-bookmark", false);
            return;
        }
        String url = t.webView.getUrl();
        JSONArray arr = loadJsonArray(KEY_BOOKMARKS);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && url.equals(o.optString("url"))) {
                showToast("Sudah ada di bookmark", false);
                return;
            }
        }
        try {
            JSONObject o = new JSONObject();
            o.put("title", t.title);
            o.put("url", url);
            o.put("time", System.currentTimeMillis());
            JSONArray next = new JSONArray();
            next.put(o);
            for (int i = 0; i < arr.length(); i++) next.put(arr.get(i));
            saveJsonArray(KEY_BOOKMARKS, next);
            showToast("Bookmark ditambahkan", false);
        } catch (Exception e) {
            showToast("Gagal menambah bookmark", false);
        }
    }

    private void recordHistory(String title, String url) {
        if (url == null || !url.toLowerCase().startsWith("https://")) return;
        // URL berparameter token/kode/password tidak dicatat sama sekali:
        // tidak muncul di riwayat/saran dan tidak tersimpan di disk.
        if (hasSensitiveParams(url)) return;
        if (url.equals(lastHistoryUrl)) return;
        lastHistoryUrl = url;
        try {
            JSONArray arr = loadJsonArray(KEY_HISTORY);
            JSONArray next = new JSONArray();
            JSONObject o = new JSONObject();
            o.put("title", (title == null || title.isEmpty()) ? displayUrl(url) : sanitizeTitle(title));
            o.put("url", url);
            o.put("time", System.currentTimeMillis());
            next.put(o);
            for (int i = 0; i < arr.length() && next.length() < 200; i++) {
                JSONObject old = arr.optJSONObject(i);
                if (old != null && !url.equals(old.optString("url"))) next.put(old);
            }
            saveJsonArray(KEY_HISTORY, next);
        } catch (Exception ignored) {
        }
    }

    private void showSavedList(final boolean bookmarks) {
        final JSONArray arr = loadJsonArray(bookmarks ? KEY_BOOKMARKS : KEY_HISTORY);
        if (arr.length() == 0) {
            showToast(bookmarks ? "Belum ada bookmark" : "Riwayat kosong", false);
            return;
        }
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(dp(12), dp(8), dp(12), dp(8));
        EditText search = new EditText(this);
        search.setHint(bookmarks ? "Cari bookmark" : "Cari riwayat");
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setTextColor(colText);
        outer.addView(search);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        outer.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(420)));
        final AlertDialog[] dialogHolder = new AlertDialog[1];
        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            list.removeAllViews();
            String q = search.getText().toString().trim().toLowerCase(Locale.US);
            JSONArray cur = loadJsonArray(bookmarks ? KEY_BOOKMARKS : KEY_HISTORY);
            int shown = 0;
            for (int i = 0; i < cur.length() && shown < 100; i++) {
                final int index = i;
                JSONObject o = cur.optJSONObject(i);
                if (o == null) continue;
                final String url = o.optString("url");
                String title = o.optString("title", url);
                if (!q.isEmpty() && !title.toLowerCase(Locale.US).contains(q)
                        && !url.toLowerCase(Locale.US).contains(q)) continue;
                shown++;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                TextView label = new TextView(this);
                label.setText(sanitizeTitle(title) + "\n" + displayUrl(url));
                label.setTextSize(15);
                label.setTextColor(colText);
                label.setPadding(dp(8), dp(10), dp(8), dp(10));
                label.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                label.setOnClickListener(v -> {
                    dismissQuietly(dialogHolder[0]);
                    navigate(url);
                });
                View delete = iconToolButton("close", colSubText);
                delete.setOnClickListener(v -> {
                    JSONArray now = loadJsonArray(bookmarks ? KEY_BOOKMARKS : KEY_HISTORY);
                    JSONArray next = new JSONArray();
                    for (int j = 0; j < now.length(); j++) {
                        if (j != index) {
                            try { next.put(now.get(j)); } catch (Exception ignored) { }
                        }
                    }
                    saveJsonArray(bookmarks ? KEY_BOOKMARKS : KEY_HISTORY, next);
                    rebuild[0].run();
                });
                row.addView(label);
                row.addView(delete);
                list.addView(row);
            }
            if (shown == 0) {
                list.addView(emptyState(bookmarks ? "bookmark" : "history",
                        bookmarks ? "Belum ada bookmark" : "Belum ada riwayat",
                        q.isEmpty() ? "Belum ada yang tersimpan di profil ini."
                                : "Tidak ada hasil untuk pencarian itu."));
            }
        };
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            public void onTextChanged(CharSequence c, int a, int b, int d) { rebuild[0].run(); }
            public void afterTextChanged(Editable e) { }
        });
        rebuild[0].run();
        dialogHolder[0] = dialog()
                .setTitle((bookmarks ? "Bookmark — " : "Riwayat — ") + profileName(profileIndex()))
                .setView(outer)
                .setNegativeButton("Tutup", null)
                .show();
    }

    private void clearHistory() {
        for (Tab t : tabs) if (t.webView != null) t.webView.clearHistory();
        profilePrefs.edit().remove(KEY_HISTORY).apply();
        showToast("Riwayat " + profileName(profileIndex()) + " dihapus", false);
    }

    // ---------- Hapus jejak situs tertentu (privasi) ----------

    private String normalizeDomainInput(String input) {
        if (input == null) return null;
        String d = input.trim().toLowerCase(Locale.US);
        if (d.isEmpty()) return null;
        if (!d.contains("://")) d = "https://" + d;
        String host = hostOf(d);
        if (host.startsWith("www.")) host = host.substring(4);
        if (host.isEmpty() || host.contains(" ") || host.contains("_")) return null;
        if (!host.equals("localhost") && !host.contains(".")) return null;
        for (String label : host.split("\\.")) {
            if (label.isEmpty() || label.startsWith("-") || label.endsWith("-")
                    || !label.matches("[a-z0-9-]+")) return null;
        }
        return host;
    }

    private boolean hostMatchesDomain(String host, String domain) {
        return host != null && (host.equals(domain) || host.endsWith("." + domain));
    }

    private boolean urlMatchesDomain(String url, String domain) {
        return url != null && hostMatchesDomain(hostOf(url), domain);
    }

    private int countMatching(JSONArray arr, String domain) {
        int n = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && urlMatchesDomain(o.optString("url"), domain)) n++;
        }
        return n;
    }

    private Set<String> matchingHosts(String domain) {
        Set<String> hosts = new LinkedHashSet<>();
        hosts.add(domain);
        hosts.add("www." + domain);
        JSONArray[] arrays = {loadJsonArray(KEY_HISTORY), loadJsonArray(KEY_BOOKMARKS)};
        for (JSONArray arr : arrays) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String host = hostOf(o.optString("url"));
                if (hostMatchesDomain(host, domain)) hosts.add(host);
            }
        }
        for (Tab t : tabs) {
            String url = t.currentUrl != null ? t.currentUrl
                    : (t.pendingUrl != null ? t.pendingUrl
                    : (t.webView != null ? t.webView.getUrl() : null));
            String host = hostOf(url == null ? "" : url);
            if (hostMatchesDomain(host, domain)) hosts.add(host);
        }
        return hosts;
    }

    private void showEraseSitePicker() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(8), dp(18), dp(8));
        TextView info = new TextView(this);
        info.setText("Pilih domain dari riwayat " + profileName(profileIndex())
                + ", atau ketik domainnya manual. Jejak hanya dihapus dari "
                + "profil ini; profil lain tidak disentuh.");
        info.setTextSize(14);
        info.setTextColor(colText);
        box.addView(info);
        final EditText manual = new EditText(this);
        manual.setHint("contoh: situs.com");
        manual.setSingleLine(true);
        manual.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        manual.setTextColor(colText);
        box.addView(manual);
        final AlertDialog[] holder = new AlertDialog[1];
        Button useManual = new Button(this);
        useManual.setText("Pakai domain ini");
        useManual.setAllCaps(false);
        useManual.setOnClickListener(v -> {
            String domain = normalizeDomainInput(manual.getText().toString());
            if (domain == null) {
                showToast("Domain tidak valid, contoh: situs.com", false);
                return;
            }
            dismissQuietly(holder[0]);
            showEraseSiteConfirm(domain);
        });
        box.addView(useManual);

        Set<String> domains = new LinkedHashSet<>();
        JSONArray history = loadJsonArray(KEY_HISTORY);
        for (int i = 0; i < history.length(); i++) {
            JSONObject o = history.optJSONObject(i);
            if (o == null) continue;
            String host = hostOf(o.optString("url"));
            if (host.startsWith("www.")) host = host.substring(4);
            if (!host.isEmpty()) domains.add(host);
        }
        if (domains.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("\nRiwayat profil ini kosong, ketik domain manual di atas.");
            empty.setTextColor(colSubText);
            box.addView(empty);
        } else {
            TextView label = new TextView(this);
            label.setText("\nDomain dari riwayat:");
            label.setTextColor(colSubText);
            box.addView(label);
            for (final String domain : domains) {
                TextView row = new TextView(this);
                row.setText(domain);
                row.setTextSize(16);
                row.setTextColor(colText);
                row.setPadding(dp(8), dp(11), dp(8), dp(11));
                row.setOnClickListener(v -> {
                    dismissQuietly(holder[0]);
                    showEraseSiteConfirm(domain);
                });
                box.addView(row);
            }
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        holder[0] = dialog()
                .setTitle("Hapus jejak situs tertentu")
                .setView(scroll)
                .setNegativeButton("Batal", null)
                .show();
    }

    private CheckBox eraseOption(LinearLayout box, String text, boolean checked) {
        CheckBox cb = new CheckBox(this);
        cb.setText(text);
        cb.setTextColor(colText);
        cb.setChecked(checked);
        box.addView(cb);
        return cb;
    }

    private void showEraseSiteConfirm(final String domain) {
        int historyCount = countMatching(loadJsonArray(KEY_HISTORY), domain);
        int bookmarkCount = countMatching(loadJsonArray(KEY_BOOKMARKS), domain);
        int tabCount = 0;
        for (Tab t : tabs) {
            String url = t.currentUrl != null ? t.currentUrl
                    : (t.pendingUrl != null ? t.pendingUrl
                    : (t.webView != null ? t.webView.getUrl() : null));
            if (!t.isHome && urlMatchesDomain(url, domain)) tabCount++;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(8), dp(18), dp(8));
        TextView info = new TextView(this);
        info.setText("Domain: " + domain + " (termasuk subdomainnya)\n"
                + "Profil: " + profileName(profileIndex()) + " saja\n\n"
                + "Pilih jejak yang dihapus. Riwayat tombol kembali tab juga "
                + "dibersihkan karena tidak bisa dihapus per situs. Berkas "
                + "unduhan dan tangkapan layar di luar aplikasi tidak ikut terhapus.");
        info.setTextSize(14);
        info.setTextColor(colText);
        box.addView(info);
        final CheckBox optHistory = eraseOption(box,
                "Riwayat kunjungan (" + historyCount + ")", true);
        final CheckBox optTabs = eraseOption(box,
                "Tab terbuka & tersimpan (" + tabCount + ")", true);
        final CheckBox optCookies = eraseOption(box,
                "Cookies domain ini (sesi login situs itu keluar)", true);
        final CheckBox optStorage = eraseOption(box,
                "Data situs/WebStorage & cache tab situs itu", true);
        final CheckBox optBookmarks = eraseOption(box,
                "Bookmark domain ini (" + bookmarkCount + ")", false);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        dialog()
                .setTitle("Hapus jejak " + domain + "?")
                .setView(scroll)
                .setPositiveButton("Hapus jejak", (d, w) -> eraseSiteTraces(domain,
                        optHistory.isChecked(), optTabs.isChecked(),
                        optCookies.isChecked(), optStorage.isChecked(),
                        optBookmarks.isChecked()))
                .setNegativeButton("Batal", null)
                .show();
    }

    private int filterJsonArray(String key, String domain) {
        JSONArray arr = loadJsonArray(key);
        JSONArray next = new JSONArray();
        int removed = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && urlMatchesDomain(o.optString("url"), domain)) {
                removed++;
            } else {
                try { next.put(arr.get(i)); } catch (Exception ignored) { }
            }
        }
        if (removed > 0) saveJsonArray(key, next);
        return removed;
    }

    private void eraseSiteTraces(String domain, boolean doHistory, boolean doTabs,
            boolean doCookies, boolean doStorage, boolean doBookmarks) {
        Set<String> hosts = matchingHosts(domain);
        int historyRemoved = doHistory ? filterJsonArray(KEY_HISTORY, domain) : 0;
        int bookmarksRemoved = doBookmarks ? filterJsonArray(KEY_BOOKMARKS, domain) : 0;

        // Pengaturan mode desktop domain itu juga jejak; ikut data situs.
        if (doStorage) {
            JSONArray arr = loadJsonArray(KEY_DESKTOP_DOMAINS);
            JSONArray next = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                String d = arr.optString(i);
                if (!hostMatchesDomain(d, domain)) next.put(d);
            }
            saveJsonArray(KEY_DESKTOP_DOMAINS, next);
        }
        phishingAllowedHosts.removeIf(h -> hostMatchesDomain(h, domain));

        int tabsRemoved = 0;
        if (doTabs) {
            boolean activeRemoved = false;
            for (int i = tabs.size() - 1; i >= 0; i--) {
                Tab t = tabs.get(i);
                String url = t.currentUrl != null ? t.currentUrl
                        : (t.pendingUrl != null ? t.pendingUrl
                        : (t.webView != null ? t.webView.getUrl() : null));
                if (!t.isHome && urlMatchesDomain(url, domain)) {
                    if (i == currentTab) activeRemoved = true;
                    tabs.remove(i);
                    destroyWebView(t.webView);
                    tabsRemoved++;
                    if (i < currentTab) currentTab--;
                }
            }
            if (tabs.isEmpty()) {
                currentTab = -1;
                newTab(true);
            } else if (activeRemoved || currentTab < 0 || currentTab >= tabs.size()) {
                switchToTab(Math.max(0, Math.min(currentTab, tabs.size() - 1)));
            } else {
                tabsButton.setText(String.valueOf(tabs.size()));
                saveTabs();
            }
        }
        if (doHistory) {
            for (Tab t : tabs) if (t.webView != null) t.webView.clearHistory();
        }
        if (doStorage) {
            for (Tab t : tabs) {
                if (t.webView == null) continue;
                String url = t.currentUrl != null ? t.currentUrl
                    : (t.webView != null ? t.webView.getUrl() : t.pendingUrl);
                if (urlMatchesDomain(url, domain)) {
                    t.webView.clearCache(true);
                    t.webView.clearFormData();
                }
            }
            for (String host : hosts) {
                WebStorage.getInstance().deleteOrigin("https://" + host);
                WebStorage.getInstance().deleteOrigin("http://" + host);
            }
        }

        int cookiesExpired = 0;
        if (doCookies) {
            CookieManager cm = CookieManager.getInstance();
            String[] paths = {"/", "/login", "/account", "/auth"};
            for (String host : hosts) {
                String raw = cm.getCookie("https://" + host + "/");
                if (raw == null || raw.trim().isEmpty()) continue;
                Set<String> names = new LinkedHashSet<>();
                for (String part : raw.split(";")) {
                    String name = part.split("=", 2)[0].trim();
                    if (!name.isEmpty()) names.add(name);
                }
                String[] cookieDomains = {host, "." + host, domain, "." + domain};
                for (String name : names) {
                    for (String cd : cookieDomains) {
                        for (String path : paths) {
                            cm.setCookie("https://" + host + "/",
                                    name + "=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; "
                                    + "Max-Age=0; Path=" + path + "; Domain=" + cd);
                        }
                    }
                    // Varian host-only tanpa atribut Domain.
                    for (String path : paths) {
                        cm.setCookie("https://" + host + "/",
                                name + "=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; "
                                + "Max-Age=0; Path=" + path);
                    }
                    cookiesExpired++;
                }
            }
            cm.flush();
        }

        String summary = "Jejak " + domain + " dihapus dari "
                + profileName(profileIndex()) + ":\n"
                + "• Riwayat: " + historyRemoved + "\n"
                + "• Tab: " + tabsRemoved + "\n"
                + "• Cookies dikedaluwarsakan: " + cookiesExpired + "\n"
                + "• Data situs: " + (doStorage ? hosts.size() + " origin" : "tidak dipilih") + "\n"
                + "• Bookmark: " + bookmarksRemoved;
        dialog()
                .setTitle("Selesai")
                .setMessage(summary)
                .setPositiveButton("OK", null)
                .show();
    }

    // ---------- Indikator loading tunggal ----------

    /** Tampilkan bilah ramping mode tak tentu (refresh/unduhan dimulai). */
    private void showTransientLoader() {
        if (pageLoader == null || pageLoading) return;
        final int gen = ++loaderGeneration;
        pageLoader.setIndeterminate();
        pageLoader.setVisibility(View.VISIBLE);
        pageLoader.postDelayed(() -> {
            if (gen == loaderGeneration && !pageLoading) hidePageLoader();
        }, 1600);
    }

    private void hidePageLoader() {
        pageLoading = false;
        loaderGeneration++;
        lastLoaderPercent = -1;
        if (pageLoader != null) {
            pageLoader.stop();
            pageLoader.setVisibility(View.GONE);
        }
    }

    /**
     * Pastikan tab aktif benar-benar berjalan sebelum memuat/menampilkan
     * halaman. Tab halaman awal di-onPause saat ditampilkan; tanpa resume
     * ini pencarian dari halaman awal dimuat dalam keadaan terjeda dan
     * tampil kosong putih dengan progres macet.
     */
    private void ensureTabRunning(Tab tab) {
        if (tab == null || tab.webView == null || tab != current() || tab.isHome) return;
        try {
            tab.webView.resumeTimers();
            tab.webView.onResume();
        } catch (Exception ignored) { }
    }

    // ---------- WebView ----------

    private WebView createWebView(final Tab tab) {
        WebView wv = new WebView(this);
        WebSettings s = wv.getSettings();
        s.setJavaScriptEnabled(true);
        s.setTextZoom(prefs.getInt(KEY_TEXT_ZOOM, 100));
        s.setDomStorageEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setSupportMultipleWindows(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setSavePassword(false);
        s.setSaveFormData(false);
        s.setGeolocationEnabled(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            s.setSafeBrowsingEnabled(true);
        }
        if (darkTheme && Build.VERSION.SDK_INT >= 29) {
            try { s.setForceDark(WebSettings.FORCE_DARK_ON); }
            catch (Exception ignored) { }
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true);

        wv.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleUrl(view, request.getUrl().toString());
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view,
                    WebResourceRequest request) {
                if (blockTrackersCached) {
                    String host = request.getUrl().getHost();
                    if (host != null && isTrackerHost(host.toLowerCase(Locale.US))) {
                        tab.blockedCount++;
                        return new WebResourceResponse("text/plain", "utf-8",
                                new java.io.ByteArrayInputStream(new byte[0]));
                    }
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                tab.blockedCount = 0;
                tab.currentUrl = url;
                if (current() != null && current().webView == view && !tab.isHome) {
                    pageLoading = true;
                    loaderGeneration++;
                    lastLoaderPercent = -1;
                    pageLoader.setProgress(4);
                    pageLoader.setVisibility(View.VISIBLE);
                }
            }

            @SuppressWarnings("deprecation")
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleUrl(view, url);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                tab.currentUrl = url;
                if (current() != null && current().webView == view) hidePageLoader();
                if (!tab.isHome && !isIncognito()) recordHistory(view.getTitle(), url);
                saveTabsSoon();
                if (current() != null && current().webView == view && !current().isHome
                        && !addressBar.hasFocus()) {
                    addressBar.setText(displayUrl(url));
                }
                if (isCookieBlockedDomain(hostOf(url))) expireCookiesForHost(hostOf(url));
            }

            @Override
            public void onReceivedError(WebView view,
                    android.webkit.WebResourceRequest request,
                    android.webkit.WebResourceError error) {
                if (request != null && request.isForMainFrame()
                        && current() != null && current().webView == view) {
                    hidePageLoader();
                }
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();
                dialog()
                        .setTitle("Koneksi tidak aman")
                        .setMessage("Sertifikat keamanan situs ini bermasalah, "
                                + "jadi halaman dibatalkan demi keamanan akun Anda.")
                        .setPositiveButton("Mengerti", null)
                        .show();
            }
            @Override
            public boolean onRenderProcessGone(WebView view,
                    android.webkit.RenderProcessGoneDetail detail) {
                // Tanpa ini, renderer WebView yang crash (memori penuh,
                // halaman berat) membunuh seluruh aplikasi = force close.
                // Pulihkan tab ini dengan WebView baru dan muat ulang URL-nya.
                final String url = tab.currentUrl != null ? tab.currentUrl
                        : view.getUrl();
                destroyWebView(view);
                if (tab.webView == view) tab.webView = null;
                tab.pendingUrl = (url != null && url.startsWith("https://"))
                        ? url : null;
                CrashLog.recordEvent("renderer-gone",
                        "RenderProcessGone didCrash="
                                + (detail != null && detail.didCrash()));
                if (isFinishing() || isDestroyed()) return true;
                // Pemutus loop: renderer mati berulang dalam semenit
                // jangan dimuat ulang terus (crash loop + panas). Tab
                // dibiarkan beku dengan URL tersimpan; pengguna bisa
                // memuat ulang manual dari menu.
                long now = System.currentTimeMillis();
                if (now - lastRendererGoneMs > 60000L) rendererGoneCount = 0;
                lastRendererGoneMs = now;
                rendererGoneCount++;
                if (tab == current()) {
                    if (rendererGoneCount >= 3) {
                        hidePageLoader();
                        if (homeScroll != null) {
                            homeScroll.setVisibility(View.VISIBLE);
                        }
                        showToast("Halaman ini berulang kali gagal dimuat; "
                                + "tab dibekukan, coba Muat ulang nanti", true);
                    } else {
                        int idx = tabs.indexOf(tab);
                        if (idx >= 0) switchToTab(idx);
                        showToast("Halaman dipulihkan setelah gangguan", true);
                    }
                } else {
                    freezeExcessTabs();
                }
                return true;
            }
        });

        wv.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onReceivedTitle(WebView view, String title) {
                if (title != null && !title.isEmpty()) tab.title = title;
                saveTabsSoon();
            }

            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (current() != null && current().webView == view) {
                    int pct = Math.max(4, Math.min(100, newProgress));
                    if (pct < 100) {
                        pageLoading = true;
                        if (Math.abs(pct - lastLoaderPercent) < 2
                                && pageLoader.getVisibility() == View.VISIBLE) return;
                        lastLoaderPercent = pct;
                        pageLoader.setProgress(pct);
                        if (pageLoader.getVisibility() != View.VISIBLE) {
                            pageLoader.setVisibility(View.VISIBLE);
                        }
                    } else if (lastLoaderPercent != 100) {
                        lastLoaderPercent = 100;
                        pageLoading = false;
                        final int gen = ++loaderGeneration;
                        pageLoader.setProgress(100);
                        pageLoader.postDelayed(() -> {
                            // Jangan sembunyikan loader muatan berikutnya.
                            if (gen == loaderGeneration && !pageLoading) {
                                pageLoader.stop();
                                pageLoader.setVisibility(View.GONE);
                                lastLoaderPercent = -1;
                            }
                        }, 220);
                    }
                }
            }

            @Override
            public boolean onShowFileChooser(WebView webView,
                    ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) {
                    try { filePathCallback.onReceiveValue(null); }
                    catch (Exception ignored) { }
                }
                filePathCallback = callback;
                try {
                    Intent intent = params.createIntent();
                    startActivityForResult(intent, REQ_FILE_CHOOSER);
                } catch (Exception e) {
                    // Callback WAJIB dipanggil null agar halaman tidak
                    // menggantung menunggu berkas selamanya.
                    try { callback.onReceiveValue(null); }
                    catch (Exception ignored) { }
                    filePathCallback = null;
                    showToast("Tidak ada aplikasi pemilih berkas", false);
                    return false;
                }
                return true;
            }
        });

        wv.setFindListener((activeMatchOrdinal, numberOfMatches, isDoneCounting) -> {
            if (current() != null && current().webView == wv
                    && findBar != null && findBar.getVisibility() == View.VISIBLE) {
                findCount.setText(numberOfMatches == 0 ? "0/0"
                        : (activeMatchOrdinal + 1) + "/" + numberOfMatches);
            }
        });
        wv.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent,
                    String contentDisposition, String mimeType, long contentLength) {
                confirmDownload(url, userAgent, contentDisposition, mimeType);
            }
        });
        return wv;
    }

    // ---------- Blokir pelacak/iklan dasar (daftar lokal) ----------

    private static final String[] TRACKER_DOMAINS = {
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "google-analytics.com", "googletagmanager.com", "adservice.google.com",
            "connect.facebook.net", "analytics.twitter.com", "ads.twitter.com",
            "bat.bing.com", "clarity.ms", "hotjar.com", "mixpanel.com",
            "segment.io", "segment.com", "amplitude.com", "fullstory.com",
            "mouseflow.com", "quantserve.com", "scorecardresearch.com",
            "taboola.com", "outbrain.com", "criteo.com", "criteo.net",
            "adroll.com", "pubmatic.com", "rubiconproject.com", "openx.net",
            "adsrvr.org", "moatads.com", "amazon-adsystem.com", "mc.yandex.ru",
            "chartbeat.com", "nr-data.net", "onesignal.com", "pushwoosh.com",
            "smartadserver.com", "adform.net", "yieldmo.com", "sharethrough.com",
            "33across.com", "indexww.com", "casalemedia.com", "bidswitch.net"};

    private static final java.util.Set<String> TRACKER_SET =
            new java.util.HashSet<>(java.util.Arrays.asList(TRACKER_DOMAINS));

    private boolean isTrackerHost(String host) {
        // Cek sufiks lewat HashSet: O(jumlah label), bukan memindai
        // seluruh daftar untuk setiap request halaman.
        String h = host;
        while (true) {
            if (TRACKER_SET.contains(h)) return true;
            int dot = h.indexOf('.');
            if (dot < 0) return false;
            h = h.substring(dot + 1);
        }
    }

    // ---------- Mode desktop per domain ----------

    private String hostOf(String url) {
        try {
            String h = Uri.parse(url).getHost();
            return h == null ? "" : h.toLowerCase(Locale.US);
        } catch (Exception e) {
            return "";
        }
    }

    private boolean isDesktopDomain(String host) {
        JSONArray arr = loadJsonArray(KEY_DESKTOP_DOMAINS);
        for (int i = 0; i < arr.length(); i++) {
            if (host.equals(arr.optString(i))) return true;
        }
        return false;
    }

    private void applyDesktopUa(Tab tab, String url) {
        ensureWebView(tab);
        if (tab == null || tab.webView == null) return;
        boolean desktop = isDesktopDomain(hostOf(url));
        tab.desktopApplied = desktop;
        tab.webView.getSettings().setUserAgentString(desktop ? DESKTOP_UA : null);
        tab.webView.getSettings().setUseWideViewPort(true);
        tab.webView.getSettings().setLoadWithOverviewMode(true);
    }

    private void toggleDesktopMode() {
        Tab t = current();
        if (t == null || t.isHome || t.currentUrl == null) {
            showToast("Buka situs dulu untuk mode desktop", false);
            return;
        }
        String host = hostOf(t.currentUrl);
        JSONArray arr = loadJsonArray(KEY_DESKTOP_DOMAINS);
        JSONArray next = new JSONArray();
        boolean found = false;
        for (int i = 0; i < arr.length(); i++) {
            String d = arr.optString(i);
            if (host.equals(d)) found = true;
            else next.put(d);
        }
        if (!found) next.put(host);
        saveJsonArray(KEY_DESKTOP_DOMAINS, next);
        applyDesktopUa(t, t.currentUrl);
        showToast(found ? "Mode desktop mati untuk " + host
                : "Mode desktop aktif untuk " + host, false);
        ensureTabRunning(t);
        if (t.webView != null) t.webView.reload();
    }

    // ---------- Peringatan phishing (heuristik lokal) ----------

    private static final String[][] BRANDS = {
            {"google", "google.com"}, {"facebook", "facebook.com"},
            {"instagram", "instagram.com"}, {"whatsapp", "whatsapp.com"},
            {"paypal", "paypal.com"}, {"apple", "apple.com"},
            {"microsoft", "microsoft.com"}, {"amazon", "amazon.com"},
            {"netflix", "netflix.com"}, {"shopee", "shopee.co.id"},
            {"tokopedia", "tokopedia.com"}, {"gopay", "gojek.com"},
            {"dana", "dana.id"}, {"ovo", "ovo.id"},
            {"bca", "bca.co.id"}, {"mandiri", "bankmandiri.co.id"},
            {"bri", "bri.co.id"}, {"prsocial", "pr.social"}};

    private int editDistance(String a, String b) {
        int[][] dp = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) dp[i][0] = i;
        for (int j = 0; j <= b.length(); j++) dp[0][j] = j;
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                dp[i][j] = Math.min(Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                        dp[i - 1][j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            }
        }
        return dp[a.length()][b.length()];
    }

    /** Alasan kecurigaan, atau null bila tampak wajar. */
    private String phishingReason(String url) {
        try {
            Uri uri = Uri.parse(url);
            String host = uri.getHost();
            if (host == null) return null;
            host = host.toLowerCase(Locale.US);
            if (uri.getUserInfo() != null) {
                return "Alamat mengandung tanda @, trik umum menyembunyikan situs tujuan asli.";
            }
            if (host.matches("\\d{1,3}(\\.\\d{1,3}){3}")) {
                return "Situs memakai alamat IP mentah, bukan nama domain.";
            }
            if (host.contains("xn--")) {
                return "Domain memakai punycode (xn--), sering dipakai meniru nama situs terkenal.";
            }
            String[] labels = host.split("\\.");
            if (labels.length > 5) {
                return "Domain punya sangat banyak subdomain, pola yang sering dipakai penipuan.";
            }
            String joined = host.replace(".", "").replace("-", "");
            String normalized = joined.replace('0', 'o').replace('1', 'l')
                    .replace('3', 'e').replace('4', 'a').replace('5', 's');
            for (String[] brand : BRANDS) {
                if (host.equals(brand[1]) || host.endsWith("." + brand[1])) continue;
                if (normalized.contains(brand[0])) {
                    return "Domain mirip merek \"" + brand[0]
                            + "\" tetapi bukan domain resminya (" + brand[1] + ").";
                }
                for (String label : labels) {
                    String lab = label.replace("-", "")
                            .replace('0', 'o').replace('1', 'l').replace('3', 'e');
                    if (lab.length() >= 5 && brand[0].length() >= 5
                            && Math.abs(lab.length() - brand[0].length()) <= 2
                            && editDistance(lab, brand[0]) <= 2
                            && !lab.equals(brand[0])) {
                        return "Domain mirip merek \"" + brand[0]
                                + "\" dengan ejaan menyimpang, bukan domain resminya ("
                                + brand[1] + ").";
                    }
                }
            }
            String hostWords = host.replace('.', ' ').replace('-', ' ');
            if (hostWords.contains("login") || hostWords.contains("verifikasi")
                    || hostWords.contains("verify") || hostWords.contains("secure")
                    || hostWords.contains("password")) {
                return "Nama domain mengandung kata login/verifikasi/aman, "
                        + "pola umum halaman penipuan.";
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    /** True bila navigasi ditahan untuk peringatan; lanjut hanya bila pengguna setuju. */
    private boolean phishingGate(final Tab tab, final String url) {
        String host = hostOf(url);
        if (phishingAllowedHosts.contains(host)) return false;
        String reason = phishingReason(url);
        if (reason == null) return false;
        dialog().setTitle("Situs mencurigakan")
                .setMessage(reason + "\n\nAlamat: " + displayUrl(url)
                        + "\n\nJangan masukkan password atau kode apa pun bila "
                        + "Anda tidak yakin ini situs aslinya.")
                .setPositiveButton("Tetap lanjut", (d, w) -> {
                    phishingAllowedHosts.add(host);
                    loadUrlInTab(tab, url);
                })
                .setNegativeButton("Batal", null)
                .show();
        return true;
    }

    private void loadUrlInTab(Tab tab, String url) {
        if (tab == null || url == null) return;
        tab.isHome = false;
        if (tab == current() && homeScroll != null) {
            homeScroll.setVisibility(View.GONE);
        }
        ensureWebView(tab);
        if (tab.webView == null) {
            // WebView gagal dibuat (penyedia WebView bermasalah): simpan
            // URL sebagai pending, jangan crash.
            tab.pendingUrl = url;
            tab.currentUrl = url;
            showToast("Mesin halaman web tidak tersedia saat ini", true);
            return;
        }
        ensureTabRunning(tab);
        applyDesktopUa(tab, url);
        if (tab.webView == null) return;
        tab.webView.getSettings().setJavaScriptEnabled(
                !isJsDisabledDomain(hostOf(url)));
        tab.currentUrl = url;
        tab.pendingUrl = null;
        tab.webView.loadUrl(url);
        if (tab == current() && !addressBar.hasFocus()) addressBar.setText(displayUrl(url));
        saveTabsSoon();
    }

    private boolean handleUrl(WebView view, String url) {
        if (url == null) return true;
        String lower = url.toLowerCase(Locale.US);
        // Tab pemilik WebView ini (bukan selalu tab aktif): navigasi
        // tab latar tidak boleh memakai gerbang/tab aktif.
        Tab tab = null;
        for (Tab candidate : tabs) {
            if (candidate.webView == view) { tab = candidate; break; }
        }
        if (lower.startsWith("https://")) {
            if (tab != null) {
                if (phishingGate(tab, url)) return true;
                // Muat manual agar UA desktop per domain diterapkan dulu.
                if (isDesktopDomain(hostOf(url)) != tab.desktopApplied) {
                    loadUrlInTab(tab, url);
                    return true;
                }
            }
            return false;
        }
        if (lower.startsWith("http://")) {
            loadInCurrent("https://" + url.substring(7));
            return true;
        }
        if (lower.startsWith("file:") || lower.startsWith("javascript:")
                || lower.startsWith("data:") || lower.startsWith("blob:")
                || lower.startsWith("about:")) {
            showToast("Tautan diblokir demi keamanan", false);
            return true;
        }
        dialog()
                .setTitle("Buka aplikasi lain?")
                .setMessage("Situs ini ingin membuka aplikasi lain:\n" + displayUrl(url))
                .setPositiveButton("Buka", (d, w) -> openExternal(url))
                .setNegativeButton("Batal", null)
                .show();
        return true;
    }

    private void openExternal(String url) {
        try {
            Intent intent;
            if (url.toLowerCase().startsWith("intent:")) {
                intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
            } else {
                intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            }
            startActivity(intent);
        } catch (Exception e) {
            showToast("Tidak bisa membuka tautan itu", false);
        }
    }

    private void confirmDownload(final String url, final String userAgent,
            final String contentDisposition, final String mimeType) {
        final String fileName = URLUtil.guessFileName(url, contentDisposition, mimeType);
        dialog()
                .setTitle("Unduh berkas?")
                .setMessage(fileName + "\n\nDari: " + displayUrl(url))
                .setPositiveButton("Unduh", (d, w) -> startDownload(url, userAgent, mimeType, fileName))
                .setNegativeButton("Batal", null)
                .show();
    }

    private void startDownload(String url, String userAgent, String mimeType, String fileName) {
        // Nama berkas dari situs tidak boleh mengandung jalur.
        fileName = new File(fileName == null ? "unduhan" : fileName).getName();
        if (fileName.isEmpty()) fileName = "unduhan";
        try {
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
            req.setMimeType(mimeType);
            req.addRequestHeader("User-Agent", userAgent);
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null) req.addRequestHeader("Cookie", cookie);
            req.setTitle(fileName);
            req.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, fileName);
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm == null) throw new Exception("DownloadManager tidak tersedia");
            long downloadId = dm.enqueue(req);
            recordDownload(fileName, url, mimeType, downloadId);
            // Indikator SkewLoader di dalam aplikasi saat unduhan dimulai;
            // progres unduhan berkas selanjutnya tampil di notifikasi sistem.
            showTransientLoader();
            showToast("Mengunduh " + fileName, false);
        } catch (Exception e) {
            showToast("Unduhan gagal dimulai", false);
        }
    }

    private void navigate(String input) {
        if (input == null) return;
        String text = input.trim();
        if (text.isEmpty()) return;
        String url;
        String lower = text.toLowerCase();
        if (lower.startsWith("https://")) {
            url = text;
        } else if (lower.startsWith("http://")) {
            url = "https://" + text.substring(7);
        } else if (!text.contains(" ") && text.contains(".")
                && !text.startsWith(".") && !text.endsWith(".")) {
            url = "https://" + text;
        } else {
            url = searchUrl(text);
        }
        loadInCurrent(url);
    }

    private void loadInCurrent(String url) {
        Tab t = current();
        if (t == null) {
            newTab(false);
            t = current();
        }
        if (phishingGate(t, url)) return;
        loadUrlInTab(t, url);
    }

    // ---------- Simpan & pulihkan tab per profil ----------

    /** Gabungkan penyimpanan tab yang beruntun (judul/progres) jadi satu. */
    private void saveTabsSoon() {
        if (rootFrame == null) { saveTabs(); return; }
        rootFrame.removeCallbacks(saveTabsRunnable);
        rootFrame.postDelayed(saveTabsRunnable, 900);
    }

    private void saveTabs() {
        if (isIncognito() || profilePrefs == null || tabs.isEmpty()) return;
        try {
            JSONArray arr = new JSONArray();
            for (Tab t : tabs) {
                JSONObject o = new JSONObject();
                String url = t.currentUrl != null ? t.currentUrl
                        : (t.pendingUrl != null ? t.pendingUrl
                        : (t.webView != null ? t.webView.getUrl() : null));
                o.put("url", t.isHome || url == null ? "" : url);
                o.put("title", t.title);
                o.put("home", t.isHome);
                o.put("group", t.group);
                arr.put(o);
            }
            profilePrefs.edit().putString(KEY_TABS, arr.toString())
                    .putInt(KEY_TABS + "_current", currentTab).apply();
        } catch (Exception ignored) { }
    }

    private void restoreTabsOrNew() {
        if (!isIncognito()) {
            try {
                JSONArray arr = new JSONArray(profilePrefs.getString(KEY_TABS, "[]"));
                if (arr.length() > 0) {
                    for (int i = 0; i < Math.min(arr.length(), 20); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        Tab tab = new Tab();
                        // Tab pulihan TIDAK dibuatkan WebView: hanya tab
                        // aktif yang hidup, sisanya beku (URL/judul saja)
                        // sampai dibuka. Dulu semua tab pulihan hidup
                        // bersamaan dan menjalankan halaman di latar.
                        String url = o.optString("url", "");
                        tab.title = o.optString("title", "Tab baru");
                        tab.group = o.optString("group", "");
                        if (o.optBoolean("home", true) || !url.startsWith("https://")) {
                            tab.isHome = true;
                        } else {
                            tab.isHome = false;
                            tab.pendingUrl = url;
                            tab.currentUrl = url;
                        }
                        tabs.add(tab);
                    }
                    if (!tabs.isEmpty()) {
                        int cur = profilePrefs.getInt(KEY_TABS + "_current", 0);
                        switchToTab(Math.max(0, Math.min(cur, tabs.size() - 1)));
                        return;
                    }
                }
            } catch (Exception ignored) { }
        }
        newTab(true);
    }

    private void newTab(boolean showHome) {
        Tab tab = new Tab();
        tab.isHome = showHome;
        tabs.add(tab);
        switchToTab(tabs.size() - 1);
        String home = prefs.getString(KEY_HOMEPAGE, "home");
        if (showHome && !isIncognito() && home.startsWith("https://")) {
            loadInCurrent(home);
        }
    }

    private void switchToTab(int index) {
        if (index < 0 || index >= tabs.size()) return;
        Tab previous = current();
        if (previous != null && previous.webView != null
                && previous != tabs.get(index)) {
            try { previous.webView.onPause(); } catch (Exception ignored) { }
        }
        currentTab = index;
        hideSuggestions();
        Tab t = tabs.get(index);
        t.lastUsedMs = System.currentTimeMillis();
        ensureWebView(t);
        webContainer.removeAllViews();
        if (t.webView != null) {
            if (t.webView.getParent() != null) {
                ((ViewGroup) t.webView.getParent()).removeView(t.webView);
            }
            webContainer.addView(t.webView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }
        // Mode aman: tab pulihan tidak dimuat otomatis; halaman awal
        // ditampilkan dan URL pending dipertahankan sampai pengguna
        // sendiri memuat ulang/membuka tab itu.
        boolean holdPending = safeMode && !t.isHome && t.pendingUrl != null;
        homeScroll.setVisibility(t.isHome || holdPending || t.webView == null
                ? View.VISIBLE : View.GONE);
        try {
            if (t.webView != null) {
                if (t.isHome || holdPending) t.webView.onPause();
                else { t.webView.resumeTimers(); t.webView.onResume(); }
            }
        } catch (Exception ignored) { }
        hidePageLoader();
        if (!t.isHome && t.pendingUrl != null && !holdPending
                && t.webView != null) {
            String pending = t.pendingUrl;
            t.pendingUrl = null;
            applyDesktopUa(t, pending);
            if (t.webView != null) t.webView.loadUrl(pending);
        }
        String url = t.currentUrl != null ? t.currentUrl
                : (t.webView != null ? t.webView.getUrl() : t.pendingUrl);
        addressBar.setText(t.isHome || url == null ? "" : displayUrl(url));
        tabsButton.setText(String.valueOf(tabs.size()));
        freezeExcessTabs();
        saveTabsSoon();
    }

    /** Buat WebView tab bila sedang beku (webView == null). */
    private void ensureWebView(Tab tab) {
        if (tab == null || tab.webView != null) return;
        try {
            tab.webView = createWebView(tab);
        } catch (Throwable e) {
            // Penyedia WebView hilang/bermasalah di perangkat: jangan
            // force close; tab tetap ada dengan URL pending-nya.
            tab.webView = null;
            CrashLog.recordEvent("webview-create-failed",
                    e.getClass().getName());
        }
    }

    /**
     * Bekukan tab: hancurkan WebView-nya, simpan URL/judul saja. Tab beku
     * tidak menjalankan JS/timer/media dan tidak memakai memori renderer;
     * saat dibuka lagi WebView dibuat ulang dan URL dimuat kembali.
     */
    private void freezeTab(Tab t) {
        if (t == null || t.webView == null || t == current()) return;
        String url = t.currentUrl != null ? t.currentUrl : t.webView.getUrl();
        if (!t.isHome && url != null && url.startsWith("https://")) {
            t.pendingUrl = url;
            t.currentUrl = url;
        }
        destroyWebView(t.webView);
        t.webView = null;
    }

    /**
     * Hemat daya agresif: maksimal 2 WebView hidup (tab aktif + satu tab
     * terakhir dipakai); sisanya dibekukan. Di mode hemat baterai hanya
     * tab aktif yang hidup.
     */
    private void freezeExcessTabs() {
        int maxLive = powerSaver ? 1 : 2;
        java.util.List<Tab> live = new ArrayList<>();
        for (Tab t : tabs) if (t.webView != null) live.add(t);
        if (live.size() <= maxLive) return;
        live.sort((a, b) -> Long.compare(b.lastUsedMs, a.lastUsedMs));
        int kept = 0;
        for (Tab t : live) {
            if (t == current()) { kept++; continue; }
            if (kept < maxLive) { kept++; continue; }
            freezeTab(t);
        }
    }

    private boolean isPowerSaverNow() {
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null && pm.isPowerSaveMode()) return true;
            BatteryManager bm = (BatteryManager) getSystemService(Context.BATTERY_SERVICE);
            if (bm != null) {
                int level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                if (level > 0 && level <= 20) return true;
            }
        } catch (Exception ignored) { }
        return false;
    }

    // ---------- Sanitasi URL sensitif ----------

    private static final String[] SENSITIVE_PARAMS = {
            "token", "access_token", "refresh_token", "id_token", "auth",
            "authorization", "password", "passwd", "pwd", "secret", "code",
            "otp", "session", "sessionid", "api_key", "apikey", "key",
            "signature", "sig", "verify", "verification", "reset", "jwt"};

    /** True bila query/fragment URL mengandung parameter sensitif. */
    private boolean hasSensitiveParams(String url) {
        if (url == null) return false;
        try {
            Uri uri = Uri.parse(url);
            if (uri.getUserInfo() != null) return true;
            String query = uri.getEncodedQuery();
            String fragment = uri.getEncodedFragment();
            String all = ((query == null ? "" : query) + "&"
                    + (fragment == null ? "" : fragment)).toLowerCase(Locale.US);
            if (all.isEmpty()) return false;
            for (String part : all.split("&")) {
                String name = part.split("=", 2)[0];
                try { name = java.net.URLDecoder.decode(name, "UTF-8"); }
                catch (Exception ignored) { }
                for (String sensitive : SENSITIVE_PARAMS) {
                    if (name.equals(sensitive) || name.endsWith("_" + sensitive)
                            || name.endsWith("-" + sensitive)) return true;
                }
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    /** URL untuk ditampilkan: domain + jalur pendek, tanpa query/token. */
    private String displayUrl(String url) {
        if (url == null) return "";
        try {
            Uri uri = Uri.parse(url);
            String host = uri.getHost();
            if (host == null) return url.length() > 60 ? url.substring(0, 60) + "…" : url;
            String path = uri.getPath() == null ? "" : uri.getPath();
            if (path.length() > 42) path = path.substring(0, 42) + "…";
            return host + path;
        } catch (Exception e) {
            return url.length() > 60 ? url.substring(0, 60) + "…" : url;
        }
    }

    /** Judul tanpa URL berparameter sensitif yang mungkin terbawa. */
    private String sanitizeTitle(String title) {
        if (title == null) return "";
        String t = title;
        int q = t.indexOf('?');
        if (q > 0 && (t.contains("token") || t.contains("password")
                || t.contains("code=") || t.contains("auth"))) {
            t = t.substring(0, q);
        }
        return t.length() > 90 ? t.substring(0, 90) + "…" : t;
    }

    /** Hapus riwayat lama yang URL-nya berparameter sensitif. */
    private void purgeSensitiveHistory() {
        if (isIncognito() || profilePrefs == null) return;
        try {
            JSONArray arr = loadJsonArray(KEY_HISTORY);
            JSONArray next = new JSONArray();
            boolean changed = false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) { changed = true; continue; }
                if (hasSensitiveParams(o.optString("url"))) { changed = true; continue; }
                next.put(o);
            }
            if (changed) saveJsonArray(KEY_HISTORY, next);
        } catch (Exception ignored) { }
    }

    private void destroyWebView(WebView wv) {
        if (wv == null) return;
        try {
            wv.stopLoading();
            if (wv.getParent() != null) {
                ((ViewGroup) wv.getParent()).removeView(wv);
            }
            wv.setWebViewClient(null);
            wv.setWebChromeClient(null);
            wv.setDownloadListener(null);
            wv.setFindListener(null);
            wv.destroy();
        } catch (Exception ignored) { }
    }

    private void closeTab(int index) {
        if (index < 0 || index >= tabs.size()) return;
        Tab closed = tabs.get(index);
        if (!closed.isHome && closed.currentUrl != null && !isIncognito()) {
            closedTabs.add(0, new String[]{closed.title, closed.currentUrl, closed.group});
            while (closedTabs.size() > 10) closedTabs.remove(closedTabs.size() - 1);
        }
        Tab t = tabs.remove(index);
        destroyWebView(t.webView);
        if (tabs.isEmpty()) {
            currentTab = -1;
            newTab(true);
            return;
        }
        switchToTab(Math.min(index, tabs.size() - 1));
    }

    private void showTabList() {
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(10), dp(10), dp(10), dp(10));
        final AlertDialog[] holder = new AlertDialog[1];
        LinearLayout row = null;
        for (int i = 0; i < tabs.size(); i++) {
            final int index = i;
            Tab t = tabs.get(i);
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                grid.addView(row);
            }
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(colCard);
            cardBg.setCornerRadius(dp(16));
            cardBg.setStroke(dp(i == currentTab ? 3 : 1),
                    i == currentTab ? profileColor(profileIndex()) : colCardStroke);
            card.setBackground(cardBg);
            card.setElevation(dp(2));
            card.setPadding(dp(12), dp(10), dp(12), dp(12));
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            cardLp.setMargins(dp(5), dp(5), dp(5), dp(5));
            card.setLayoutParams(cardLp);

            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            TextView fav = new TextView(this);
            String host = t.isHome ? "" : hostOf(t.currentUrl == null ? "" : t.currentUrl);
            fav.setText(t.isHome ? "E" : (host.isEmpty() ? "?"
                    : host.substring(0, 1).toUpperCase(Locale.US)));
            fav.setTextColor(Color.WHITE);
            fav.setGravity(Gravity.CENTER);
            GradientDrawable favBg = new GradientDrawable();
            favBg.setShape(GradientDrawable.OVAL);
            favBg.setColor(profileColor(profileIndex()));
            fav.setBackground(favBg);
            fav.setLayoutParams(new LinearLayout.LayoutParams(dp(28), dp(28)));
            head.addView(fav);
            TextView title = new TextView(this);
            title.setText("  " + (t.isHome ? "Tab baru" : t.title));
            title.setTextSize(15);
            title.setTextColor(colText);
            title.setSingleLine(true);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            title.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            head.addView(title);
            View close = iconToolButton("close", colSubText);
            close.setOnClickListener(v -> {
                dismissQuietly(holder[0]);
                closeTab(index);
            });
            head.addView(close);
            card.addView(head);

            TextView urlLabel = new TextView(this);
            urlLabel.setText(t.isHome ? "Halaman awal"
                    : displayUrl(t.currentUrl == null ? "" : t.currentUrl));
            urlLabel.setTextSize(12);
            urlLabel.setTextColor(colSubText);
            urlLabel.setSingleLine(true);
            urlLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);
            urlLabel.setPadding(0, dp(8), 0, dp(14));
            card.addView(urlLabel);
            if (i == currentTab) {
                TextView active = new TextView(this);
                active.setText("Tab aktif");
                active.setTextSize(12);
                active.setTextColor(profileColor(profileIndex()));
                card.addView(active);
            }
            if (t.group != null && !t.group.isEmpty()) {
                TextView groupLabel = new TextView(this);
                groupLabel.setText("Grup: " + t.group);
                groupLabel.setTextSize(12);
                groupLabel.setTextColor(profileColor(profileIndex()));
                card.addView(groupLabel);
            }
            card.setOnClickListener(v -> {
                switchToTab(index);
                dismissQuietly(holder[0]);
            });
            card.setOnLongClickListener(v -> {
                dismissQuietly(holder[0]);
                showTabGroupPicker(index);
                return true;
            });
            row.addView(card);
            if (i == tabs.size() - 1 && tabs.size() % 2 == 1) {
                View spacer = new View(this);
                spacer.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(spacer);
            }
        }
        Button addBtn = new Button(this);
        addBtn.setText("Tab baru");
        addBtn.setAllCaps(false);
        addBtn.setTextColor(colText);
        GradientDrawable addBg = new GradientDrawable();
        addBg.setColor(colCard);
        addBg.setCornerRadius(dp(22));
        addBg.setStroke(dp(1), colCardStroke);
        addBtn.setBackground(addBg);
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        addLp.setMargins(dp(5), dp(10), dp(5), dp(5));
        addBtn.setLayoutParams(addLp);
        addBtn.setOnClickListener(v -> {
            dismissQuietly(holder[0]);
            newTab(true);
        });
        grid.addView(addBtn);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(makeElegantBackground());
        scroll.addView(grid);
        holder[0] = dialog().setTitle("Tab (" + tabs.size() + ") \u2014 "
                        + profileName(profileIndex()))
                .setView(scroll)
                .setNegativeButton("Tutup", null)
                .show();
    }

    // ---------- Menu ----------

    private void showMenu() {
        Tab t = current();
        boolean desktop = t != null && !t.isHome && t.currentUrl != null
                && isDesktopDomain(hostOf(t.currentUrl));
        boolean blockTrackers = prefs.getBoolean(KEY_BLOCK_TRACKERS, true);
        int blocked = t == null ? 0 : t.blockedCount;
        // {ikon vektor, label, berbahaya?}
        final String[][] rows = {
                {"refresh", "Muat ulang", ""},
                {"forward", "Maju", ""},
                {"plus", "Tab baru", ""},
                {"incognito", "Tab samaran baru", ""},
                {"reopen", "Buka lagi tab yang ditutup", ""},
                {"", "", ""},
                {"search", "Cari di halaman", ""},
                {"share", "Bagikan halaman", ""},
                {"copy", "Salin tautan", ""},
                {"home", "Tambahkan ke Layar utama", ""},
                {"", "", ""},
                {"star", "Bookmark halaman ini", ""},
                {"bookmark", "Bookmark", ""},
                {"export", "Ekspor bookmark", ""},
                {"import", "Impor bookmark", ""},
                {"history", "Riwayat", ""},
                {"download", "Unduhan", ""},
                {"reading-save", "Simpan ke daftar bacaan", ""},
                {"book", "Daftar bacaan", ""},
                {"", "", ""},
                {"desktop", "Mode desktop" + (desktop ? " \u2713" : ""), ""},
                {"settings", "Setelan situs ini", ""},
                {"translate", "Terjemahkan halaman", ""},
                {"reader", "Mode baca", ""},
                {"mic", "Pencarian suara", ""},
                {"qr", "Pindai kode QR", ""},
                {"", "", ""},
                {"profile", "Ganti profil akun (" + profileName(profileIndex()) + ")", ""},
                {"edit", "Ganti nama profil ini", ""},
                {"palette", "Warna profil ini", ""},
                {"lock", "Kunci PIN profil ini"
                        + (!isIncognito() && hasPin(profileIndex()) ? " \u2713" : ""), ""},
                {"", "", ""},
                {"settings", "Pengaturan", ""},
                {"shield", "Blokir pelacak & iklan" + (blockTrackers
                        ? " \u2713 (" + blocked + " diblokir di halaman ini)" : ""), ""},
                {"", "", ""},
                {"update", "Cek update", ""},
                {"broom", "Hapus cookies & cache", "danger"},
                {"trash", "Hapus riwayat", "danger"},
                {"eraser", "Hapus jejak situs tertentu", "danger"},
                {"info", "Tentang", ""},
        };
        if (isIncognito()) rows[3] = new String[]{"close", "Akhiri sesi samaran", "danger"};

        final Dialog sheet = new Dialog(this,
                android.R.style.Theme_Material_NoActionBar);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(safeMode
                ? roundedBg(colSheet, 30, colCardStroke)
                : new ElegantBackground(darkTheme,
                        getResources().getDisplayMetrics().density, 30f));
        panel.setElevation(dp(12));
        panel.setPadding(0, dp(10), 0, dp(18));

        // Pegangan geser.
        View handle = new View(this);
        GradientDrawable handleBg = roundedBg(
                darkTheme ? Color.argb(120, 200, 208, 224) : Color.argb(90, 148, 158, 176),
                3, 0);
        handle.setBackground(handleBg);
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(dp(44), dp(5));
        handleLp.gravity = Gravity.CENTER_HORIZONTAL;
        handleLp.setMargins(0, dp(2), 0, dp(12));
        handle.setLayoutParams(handleLp);
        panel.addView(handle);

        // Kepala: logo kecil + nama + label profil berwarna aksen.
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(22), 0, dp(22), dp(12));
        android.widget.ImageView logo = new android.widget.ImageView(this);
        try { logo.setImageResource(R.mipmap.ic_launcher); } catch (Exception ignored) { }
        logo.setLayoutParams(new LinearLayout.LayoutParams(dp(34), dp(34)));
        head.addView(logo);
        LinearLayout headText = new LinearLayout(this);
        headText.setOrientation(LinearLayout.VERTICAL);
        headText.setPadding(dp(12), 0, 0, 0);
        TextView headTitle = new TextView(this);
        headTitle.setText("Estte Browser");
        headTitle.setTextSize(17);
        headTitle.setTextColor(colText);
        headTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        headText.addView(headTitle);
        TextView headSub = new TextView(this);
        headSub.setText(profileName(profileIndex()));
        headSub.setTextSize(13);
        headSub.setTextColor(profileColor(profileIndex()));
        headText.addView(headSub);
        head.addView(headText);
        panel.addView(head);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(10), 0, dp(10), 0);
        for (String[] rowData : rows) {
            if (rowData[1].isEmpty()) {
                View sep = new View(this);
                sep.setBackgroundColor(colCardStroke);
                LinearLayout.LayoutParams sepLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
                sepLp.setMargins(dp(18), dp(7), dp(18), dp(7));
                sep.setLayoutParams(sepLp);
                list.addView(sep);
                continue;
            }
            final String labelText = rowData[1];
            boolean danger = "danger".equals(rowData[2]);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(52));
            row.setPadding(dp(14), dp(6), dp(14), dp(6));
            row.setBackground(rippleBg(16));
            row.setClickable(true);
            row.setFocusable(true);
            FrameLayout iconChip = new FrameLayout(this);
            GradientDrawable chipBg = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    danger ? (darkTheme
                            ? new int[]{Color.rgb(74, 44, 52), Color.rgb(62, 38, 48)}
                            : new int[]{Color.rgb(252, 232, 228), Color.rgb(248, 220, 214)})
                        : (darkTheme
                            ? new int[]{Color.rgb(54, 57, 65), Color.rgb(43, 45, 52)}
                            : new int[]{Color.rgb(244, 245, 248), Color.rgb(232, 235, 240)}));
            chipBg.setCornerRadius(dp(13));
            iconChip.setBackground(chipBg);
            IconView icon = new IconView(this, rowData[0],
                    danger ? colDanger : profileColor(profileIndex()));
            icon.setPadding(dp(8), dp(8), dp(8), dp(8));
            iconChip.addView(icon, new FrameLayout.LayoutParams(dp(38), dp(38)));
            row.addView(iconChip);
            TextView label = new TextView(this);
            label.setText(labelText);
            label.setTextSize(15.5f);
            label.setTextColor(danger ? colDanger : colText);
            label.setPadding(dp(15), 0, 0, 0);
            label.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(label);
            row.setOnClickListener(v -> {
                sheet.dismiss();
                onMenuLabel(labelText);
            });
            list.addView(row);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(list);
        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.72f);
        panel.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, maxH));

        sheet.setContentView(panel);
        Window w = sheet.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(
                    Color.TRANSPARENT));
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setDimAmount(0.45f);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        sheet.setCanceledOnTouchOutside(true);
        openDialogs.add(sheet);
        sheet.setOnDismissListener(x -> openDialogs.remove(sheet));
        // Geser panel ke bawah untuk menutup.
        final float[] downY = {0f};
        panel.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) downY[0] = ev.getRawY();
            if (ev.getAction() == MotionEvent.ACTION_UP
                    && ev.getRawY() - downY[0] > dp(70)) {
                sheet.dismiss();
                return true;
            }
            return false;
        });
        if (isFinishing() || isDestroyed()) return;
        try { sheet.show(); } catch (Exception e) { return; }
        if (animationsEnabled()) {
            panel.setTranslationY(dp(320));
            panel.setAlpha(0.4f);
            panel.animate().translationY(0).alpha(1f).setDuration(300)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .start();
        }
    }

    /** Muat ulang tab aktif; di mode aman memuat URL pending tab itu. */
    private void reloadCurrent() {
        Tab t = current();
        if (t == null || t.isHome) return;
        if (t.pendingUrl != null) {
            String pending = t.pendingUrl;
            t.pendingUrl = null;
            if (homeScroll != null) homeScroll.setVisibility(View.GONE);
            loadUrlInTab(t, pending);
            return;
        }
        ensureWebView(t);
        if (t.webView == null) return;
        ensureTabRunning(t);
        t.webView.reload();
    }

    private void onMenuLabel(String label) {
        Tab t = current();
        String key = label.replace(" \u2713", "");
        int paren = key.indexOf(" (");
        if (paren > 0 && !key.startsWith("Ganti profil")) key = key.substring(0, paren);
        switch (key) {
            case "Muat ulang": reloadCurrent(); break;
            case "Maju": if (t != null && t.webView != null && t.webView.canGoForward()) t.webView.goForward(); break;
            case "Tab baru": newTab(true); break;
            case "Tab samaran baru": openIncognito(); break;
            case "Akhiri sesi samaran": endIncognitoSession(); break;
            case "Buka lagi tab yang ditutup": reopenClosedTab(); break;
            case "Cari di halaman": showFindBar(); break;
            case "Bagikan halaman": shareCurrentPage(); break;
            case "Salin tautan": copyCurrentLink(); break;
            case "Tambahkan ke Layar utama": addToHomeScreen(); break;
            case "Bookmark halaman ini": addBookmarkCurrent(); break;
            case "Bookmark": showSavedList(true); break;
            case "Ekspor bookmark": exportBookmarks(); break;
            case "Impor bookmark": importBookmarks(); break;
            case "Riwayat": showSavedList(false); break;
            case "Unduhan": showDownloads(); break;
            case "Simpan ke daftar bacaan": addToReadingList(); break;
            case "Daftar bacaan": showReadingList(); break;
            case "Mode desktop": toggleDesktopMode(); break;
            case "Setelan situs ini": showSiteSettings(); break;
            case "Terjemahkan halaman": translatePage(); break;
            case "Mode baca": readerMode(); break;
            case "Pencarian suara": voiceSearch(); break;
            case "Pindai kode QR": scanQr(); break;
            case "Ganti nama profil ini": showRenameProfile(); break;
            case "Warna profil ini": showProfileColorPicker(); break;
            case "Kunci PIN profil ini": showPinSettings(); break;
            case "Pengaturan": showSettings(); break;
            case "Blokir pelacak & iklan": {
                boolean now = !blockTrackersCached;
                blockTrackersCached = now;
                prefs.edit().putBoolean(KEY_BLOCK_TRACKERS, now).apply();
                showToast(now ? "Blokir pelacak & iklan aktif"
                        : "Blokir pelacak & iklan mati", false);
                if (t != null && !t.isHome && t.webView != null) {
                    ensureTabRunning(t);
                    t.webView.reload();
                }
                break;
            }
            case "Cek update": checkUpdate(true); break;
            case "Hapus cookies & cache": confirmClearCookies(); break;
            case "Hapus riwayat": clearHistory(); break;
            case "Hapus jejak situs tertentu": showEraseSitePicker(); break;
            case "Tentang": showAbout(); break;
            default:
                if (key.startsWith("Ganti profil akun")) showProfilePicker();
                break;
        }
    }

    // ---------- Bilah alamat & kotak pencarian (omnibox) ----------

    /**
     * Perbaikan bug v1.5: inputType lama hanya TYPE_TEXT_VARIATION_URI
     * tanpa TYPE_CLASS_TEXT, sehingga kelas input menjadi TYPE_NULL dan
     * EditText tidak bisa diketik/difokuskan keyboard. Di sini kelas teks
     * dipasang lengkap, fokus membuka keyboard + memilih semua teks,
     * Enter memuat alamat/pencarian, dan saran lokal tampil saat mengetik.
     */
    private void setupOmnibox(final EditText box, final boolean isAddress) {
        box.setSingleLine(true);
        box.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_URI
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        box.setImeOptions(isAddress ? EditorInfo.IME_ACTION_GO
                : EditorInfo.IME_ACTION_SEARCH);
        box.setSelectAllOnFocus(true);
        box.setFocusable(true);
        box.setFocusableInTouchMode(true);
        box.setOnClickListener(v -> {
            if (!box.hasFocus()) focusOmnibox(box);
        });
        box.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                omniboxSubmitted = false;
                box.post(() -> {
                    box.selectAll();
                    showKeyboard(box);
                    // Saran TIDAK tampil hanya karena fokus: dulu panel
                    // riwayat langsung menutupi separuh layar (termasuk
                    // URL sensitif) begitu bilah alamat diketuk.
                    hideSuggestions();
                });
            } else {
                box.postDelayed(() -> {
                    if (!box.hasFocus()
                            && !(addressBar != null && addressBar.hasFocus())
                            && !(homeSearchBox != null && homeSearchBox.hasFocus())) {
                        hideSuggestions();
                        if (!omniboxSubmitted) restoreAddressText();
                    }
                }, 250);
            }
        });
        box.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            public void onTextChanged(CharSequence c, int a, int b, int d) {
                if (rootFrame != null) rootFrame.removeCallbacks(suggestionsRunnable);
                if (!box.hasFocus() || c.toString().trim().length() < 2) {
                    hideSuggestions();
                    return;
                }
                if (rootFrame != null) {
                    // Debounce: jangan bangun ulang panel tiap ketikan.
                    rootFrame.postDelayed(suggestionsRunnable, 220);
                }
            }
            public void afterTextChanged(Editable e) { }
        });
        box.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO
                    || actionId == EditorInfo.IME_ACTION_SEARCH
                    || actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                        && event.getAction() == KeyEvent.ACTION_DOWN)) {
                submitOmnibox(box);
                return true;
            }
            return false;
        });
        box.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN) {
                submitOmnibox(box);
                return true;
            }
            return false;
        });
    }

    private void focusOmnibox(EditText box) {
        box.requestFocus();
        box.post(() -> {
            box.selectAll();
            showKeyboard(box);
        });
    }

    private void showKeyboard(View view) {
        InputMethodManager imm =
                (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT);
    }

    private void submitOmnibox(EditText box) {
        String text = box.getText().toString().trim();
        if (text.isEmpty()) return;
        Tab cur = current();
        if (cur != null && !cur.isHome && cur.currentUrl != null
                && text.equals(displayUrl(cur.currentUrl))) {
            // Bilah alamat menampilkan versi tersanitasi; Enter tanpa
            // mengubah teks tidak memuat ulang URL terpotong.
            omniboxSubmitted = true;
            hideSuggestions();
            hideKeyboard();
            return;
        }
        omniboxSubmitted = true;
        hideSuggestions();
        navigate(text);
        hideKeyboard();
        Tab t = current();
        if (t != null && t.webView != null) t.webView.requestFocus();
    }

    private void cancelOmniboxEdit() {
        omniboxSubmitted = false;
        hideSuggestions();
        restoreAddressText();
        hideKeyboard();
        if (homeSearchBox != null) homeSearchBox.clearFocus();
    }

    private void restoreAddressText() {
        Tab t = current();
        if (t == null || addressBar == null) return;
        String url = t.currentUrl != null ? t.currentUrl
                : (t.webView != null ? t.webView.getUrl() : t.pendingUrl);
        addressBar.setText(t.isHome || url == null ? "" : displayUrl(url));
    }

    private void hideSuggestions() {
        if (suggestionBox != null) suggestionBox.setVisibility(View.GONE);
    }

    /** Saran hanya dari riwayat + bookmark profil aktif; tidak ke server. */
    private void updateSuggestions(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.US);
        if (suggestionBox == null || isIncognito() || q.length() < 2) {
            hideSuggestions();
            return;
        }
        // Cache hasil parse JSON: panel tidak mem-parse ulang riwayat +
        // bookmark (ratusan entri) pada setiap ketikan.
        String raw = profilePrefs.getString(KEY_BOOKMARKS, "[]") + "\n"
                + profilePrefs.getString(KEY_HISTORY, "[]");
        JSONArray[] sources;
        if (raw.equals(cachedSuggestionRaw) && cachedSuggestionSources != null) {
            sources = cachedSuggestionSources;
        } else {
            sources = new JSONArray[]{loadJsonArray(KEY_BOOKMARKS),
                    loadJsonArray(KEY_HISTORY)};
            cachedSuggestionRaw = raw;
            cachedSuggestionSources = sources;
        }
        suggestionBox.removeAllViews();
        Set<String> seen = new HashSet<>();
        int shown = 0;
        String[] badges = {"star", "history"};
        for (int sIdx = 0; sIdx < sources.length && shown < 4; sIdx++) {
            JSONArray arr = sources[sIdx];
            for (int i = 0; i < arr.length() && shown < 4; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                final String url = o.optString("url");
                String title = o.optString("title", url);
                if (url.isEmpty() || seen.contains(url)) continue;
                // URL berparameter token/kode/password tidak pernah
                // disarankan, walau cocok dengan ketikan.
                if (hasSensitiveParams(url)) continue;
                if (!sanitizeTitle(title).toLowerCase(Locale.US).contains(q)
                        && !displayUrl(url).toLowerCase(Locale.US).contains(q)) continue;
                seen.add(url);
                shown++;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(12), dp(7), dp(12), dp(7));
                row.setBackground(rippleBg(14));
                IconView badge = new IconView(this, badges[sIdx],
                        sIdx == 0 ? profileColor(profileIndex()) : colSubText);
                badge.setLayoutParams(new LinearLayout.LayoutParams(dp(26), dp(26)));
                badge.setPadding(dp(3), dp(4), dp(5), dp(4));
                row.addView(badge);
                TextView label = new TextView(this);
                label.setText(sanitizeTitle(title) + "\n" + displayUrl(url));
                label.setTextSize(13.5f);
                label.setTextColor(colText);
                label.setSingleLine(false);
                label.setMaxLines(2);
                label.setEllipsize(android.text.TextUtils.TruncateAt.END);
                row.addView(label, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.setOnClickListener(v -> {
                    omniboxSubmitted = true;
                    hideSuggestions();
                    navigate(url);
                    hideKeyboard();
                });
                suggestionBox.addView(row);
            }
        }
        suggestionBox.setVisibility(shown > 0 ? View.VISIBLE : View.GONE);
    }

    // ---------- Cari di halaman ----------

    private LinearLayout buildFindBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(10), dp(4), dp(6), dp(4));
        bar.setBackground(roundedBg(colSheet, 0, 0));
        bar.setElevation(dp(4));
        findInput = new EditText(this);
        findInput.setHint("Cari di halaman");
        findInput.setSingleLine(true);
        findInput.setInputType(InputType.TYPE_CLASS_TEXT);
        findInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        findInput.setTextColor(colText);
        findInput.setTextSize(15);
        bar.addView(findInput, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        findCount = new TextView(this);
        findCount.setText("0/0");
        findCount.setTextColor(colSubText);
        findCount.setPadding(dp(8), 0, dp(4), 0);
        bar.addView(findCount);
        View prev = iconToolButton("chevron-up", colText);
        prev.setOnClickListener(v -> {
            Tab t = current();
            if (t != null && t.webView != null) t.webView.findNext(false);
        });
        bar.addView(prev);
        View next = iconToolButton("chevron-down", colText);
        next.setOnClickListener(v -> {
            Tab t = current();
            if (t != null && t.webView != null) t.webView.findNext(true);
        });
        bar.addView(next);
        View close = iconToolButton("close", colText);
        close.setOnClickListener(v -> closeFindBar());
        bar.addView(close);
        findInput.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            public void onTextChanged(CharSequence c, int a, int b, int d) {
                Tab t = current();
                if (t == null || t.isHome || t.webView == null) return;
                String q = c.toString();
                if (q.isEmpty()) {
                    t.webView.clearMatches();
                    findCount.setText("0/0");
                } else {
                    t.webView.findAllAsync(q);
                }
            }
            public void afterTextChanged(Editable e) { }
        });
        findInput.setOnEditorActionListener((v, actionId, event) -> {
            Tab t = current();
            if (t != null && t.webView != null) t.webView.findNext(true);
            return true;
        });
        return bar;
    }

    private void showFindBar() {
        Tab t = current();
        if (t == null || t.isHome) {
            showToast("Buka halaman dulu untuk mencari di halaman", false);
            return;
        }
        findBar.setVisibility(View.VISIBLE);
        focusOmnibox(findInput);
        String q = findInput.getText().toString();
        if (!q.isEmpty() && t.webView != null) t.webView.findAllAsync(q);
    }

    private void closeFindBar() {
        findBar.setVisibility(View.GONE);
        Tab t = current();
        if (t != null && t.webView != null) t.webView.clearMatches();
        hideKeyboard();
        findInput.clearFocus();
    }

    // ---------- Bagikan, salin, Layar utama ----------

    private String currentPageUrl() {
        Tab t = current();
        if (t == null || t.isHome) return null;
        return t.currentUrl != null ? t.currentUrl
                : (t.webView != null ? t.webView.getUrl() : t.pendingUrl);
    }

    private void shareCurrentPage() {
        String url = currentPageUrl();
        if (url == null) {
            showToast("Buka halaman dulu untuk dibagikan", false);
            return;
        }
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_SUBJECT, current().title);
        intent.putExtra(Intent.EXTRA_TEXT, current().title + "\n" + url);
        try {
            startActivity(Intent.createChooser(intent, "Bagikan halaman"));
        } catch (Exception e) {
            showToast("Tidak ada aplikasi untuk berbagi", false);
        }
    }

    private void copyCurrentLink() {
        String url = currentPageUrl();
        if (url == null) {
            showToast("Buka halaman dulu untuk menyalin tautan", false);
            return;
        }
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("tautan", url));
            showToast("Tautan disalin", false);
        }
    }

    private void addToHomeScreen() {
        String url = currentPageUrl();
        if (url == null) {
            showToast("Buka halaman dulu untuk ditambah ke Layar utama", false);
            return;
        }
        try {
            ShortcutManager sm = getSystemService(ShortcutManager.class);
            if (sm == null || !sm.isRequestPinShortcutSupported()) {
                showToast("Launcher tidak mendukung pintasan", true);
                return;
            }
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url),
                    this, MainActivity.class);
            String name = current().title == null || current().title.isEmpty()
                    ? hostOf(url) : current().title;
            if (name.length() > 24) name = name.substring(0, 24);
            ShortcutInfo info = new ShortcutInfo.Builder(this,
                    "situs-" + Math.abs(url.hashCode()))
                    .setShortLabel(name)
                    .setLongLabel(name)
                    .setIcon(Icon.createWithResource(this, R.mipmap.ic_launcher))
                    .setIntent(intent)
                    .build();
            sm.requestPinShortcut(info, null);
            showToast("Ikuti dialog launcher untuk menambah pintasan", true);
        } catch (Exception e) {
            showToast("Gagal membuat pintasan", false);
        }
    }

    private void handleViewIntent(Intent intent) {
        if (intent == null || intent.getData() == null) return;
        String url = intent.getData().toString();
        if (url.startsWith("https://") || url.startsWith("http://")) {
            navigate(url);
        }
    }

    // ---------- Unduhan ----------

    private void recordDownload(String name, String url, String mime, long id) {
        if (isIncognito()) return;
        try {
            JSONObject o = new JSONObject();
            o.put("name", name);
            o.put("url", url);
            o.put("mime", mime == null ? "" : mime);
            o.put("id", id);
            o.put("time", System.currentTimeMillis());
            JSONArray arr = loadJsonArray(KEY_DOWNLOADS);
            JSONArray next = new JSONArray();
            next.put(o);
            for (int i = 0; i < arr.length() && next.length() < 100; i++) next.put(arr.get(i));
            saveJsonArray(KEY_DOWNLOADS, next);
        } catch (Exception ignored) { }
    }

    private void showDownloads() {
        final JSONArray arr = loadJsonArray(KEY_DOWNLOADS);
        if (arr.length() == 0) {
            dialog().setTitle("Unduhan")
                    .setView(emptyState("download", "Belum ada unduhan",
                            "Berkas yang Anda unduh lewat Estte akan muncul di sini."))
                    .setPositiveButton("Tutup", null).show();
            return;
        }
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(8), dp(8), dp(8), dp(8));
        final AlertDialog[] holder = new AlertDialog[1];
        for (int i = 0; i < arr.length(); i++) {
            final int index = i;
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            final String name = o.optString("name");
            final String mime = o.optString("mime");
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            IconView dlIcon = new IconView(this, "download", profileColor(profileIndex()));
            dlIcon.setLayoutParams(new LinearLayout.LayoutParams(dp(34), dp(34)));
            dlIcon.setPadding(dp(6), dp(7), dp(6), dp(7));
            row.addView(dlIcon);
            TextView label = new TextView(this);
            label.setText(name + "\n" + displayUrl(o.optString("url")));
            label.setTextSize(14);
            label.setTextColor(colText);
            label.setPadding(dp(8), dp(10), dp(8), dp(10));
            label.setMaxLines(2);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            label.setOnClickListener(v -> openDownloadedFile(name, mime));
            View delete = iconToolButton("close", colSubText);
            delete.setOnClickListener(v -> {
                JSONArray cur = loadJsonArray(KEY_DOWNLOADS);
                JSONArray next = new JSONArray();
                for (int j = 0; j < cur.length(); j++) {
                    if (j != index) {
                        try { next.put(cur.get(j)); } catch (Exception ignored) { }
                    }
                }
                saveJsonArray(KEY_DOWNLOADS, next);
                dismissQuietly(holder[0]);
                showToast("Dihapus dari daftar unduhan", false);
            });
            row.addView(label);
            row.addView(delete);
            list.addView(row);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        holder[0] = dialog().setTitle("Unduhan — " + profileName(profileIndex()))
                .setView(scroll)
                .setNegativeButton("Tutup", null)
                .show();
    }

    private void openDownloadedFile(String name, String mime) {
        try {
            File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (dir == null) throw new Exception("folder unduhan tidak tersedia");
            File file = new File(dir, new File(name).getName());
            if (!file.getCanonicalPath().startsWith(
                    dir.getCanonicalPath() + File.separator)) {
                showToast("Nama berkas tidak valid", true);
                return;
            }
            if (!file.exists()) {
                showToast("Berkas tidak ditemukan (mungkin belum selesai "
                        + "atau sudah dipindah)", true);
                return;
            }
            String type = mime;
            if (type == null || type.isEmpty()) {
                String ext = MimeTypeMap.getFileExtensionFromUrl(name);
                type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
                if (type == null) type = "*/*";
            }
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(UpdateFileProvider.uriForDownload(this, file), type);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (Exception e) {
            showToast("Tidak ada aplikasi untuk membuka berkas ini", true);
        }
    }

    // ---------- Tab tertutup & grup tab ----------

    private void reopenClosedTab() {
        if (closedTabs.isEmpty()) {
            showToast("Tidak ada tab tertutup", false);
            return;
        }
        String[] closed = closedTabs.remove(0);
        newTab(false);
        Tab t = current();
        if (t != null) {
            t.title = closed[0];
            t.group = closed[2];
        }
        navigate(closed[1]);
    }

    private void showTabGroupPicker(final int index) {
        final String[] groups = {"Tanpa grup", "Kerja", "Pribadi", "Belanja", "Hiburan"};
        dialog().setTitle("Grup tab")
                .setItems(groups, (d, which) -> {
                    if (index >= 0 && index < tabs.size()) {
                        tabs.get(index).group = which == 0 ? "" : groups[which];
                        saveTabs();
                        showToast(which == 0 ? "Tab dikeluarkan dari grup"
                                : "Tab masuk grup " + groups[which], false);
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    // ---------- Daftar bacaan ----------

    private void addToReadingList() {
        String url = currentPageUrl();
        if (url == null || isIncognito()) {
            showToast(isIncognito()
                    ? "Mode samaran tidak menyimpan daftar bacaan"
                    : "Buka halaman dulu untuk disimpan", false);
            return;
        }
        JSONArray arr = loadJsonArray(KEY_READING);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && url.equals(o.optString("url"))) {
                showToast("Sudah ada di daftar bacaan", false);
                return;
            }
        }
        try {
            JSONObject o = new JSONObject();
            o.put("title", current().title);
            o.put("url", url);
            o.put("read", false);
            o.put("time", System.currentTimeMillis());
            JSONArray next = new JSONArray();
            next.put(o);
            for (int i = 0; i < arr.length() && next.length() < 200; i++) {
                next.put(arr.get(i));
            }
            saveJsonArray(KEY_READING, next);
            showToast("Disimpan ke daftar bacaan", false);
        } catch (Exception e) {
            showToast("Gagal menyimpan", false);
        }
    }

    private void showReadingList() {
        final JSONArray arr = loadJsonArray(KEY_READING);
        if (arr.length() == 0) {
            dialog().setTitle("Daftar bacaan")
                    .setView(emptyState("book", "Daftar bacaan kosong",
                            "Simpan halaman lewat menu untuk dibaca nanti."))
                    .setPositiveButton("Tutup", null).show();
            return;
        }
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(8), dp(8), dp(8), dp(8));
        final AlertDialog[] holder = new AlertDialog[1];
        for (int i = 0; i < arr.length(); i++) {
            final int index = i;
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            final String url = o.optString("url");
            boolean read = o.optBoolean("read", false);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            IconView stIcon = new IconView(this, read ? "check" : "book",
                    read ? colSubText : profileColor(profileIndex()));
            stIcon.setLayoutParams(new LinearLayout.LayoutParams(dp(34), dp(34)));
            stIcon.setPadding(dp(6), dp(7), dp(6), dp(7));
            row.addView(stIcon);
            TextView label = new TextView(this);
            label.setText(sanitizeTitle(o.optString("title", url)) + "\n" + displayUrl(url));
            label.setTextSize(14);
            label.setTextColor(read ? colSubText : colText);
            label.setPadding(dp(8), dp(10), dp(8), dp(10));
            label.setMaxLines(2);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            label.setOnClickListener(v -> {
                markReadingRead(index);
                dismissQuietly(holder[0]);
                navigate(url);
            });
            View delete = iconToolButton("close", colSubText);
            delete.setOnClickListener(v -> {
                JSONArray cur = loadJsonArray(KEY_READING);
                JSONArray next = new JSONArray();
                for (int j = 0; j < cur.length(); j++) {
                    if (j != index) {
                        try { next.put(cur.get(j)); } catch (Exception ignored) { }
                    }
                }
                saveJsonArray(KEY_READING, next);
                dismissQuietly(holder[0]);
                showToast("Dihapus dari daftar bacaan", false);
            });
            row.addView(label);
            row.addView(delete);
            list.addView(row);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        holder[0] = dialog().setTitle("Daftar bacaan — " + profileName(profileIndex()))
                .setView(scroll)
                .setNegativeButton("Tutup", null)
                .show();
    }

    private void markReadingRead(int index) {
        try {
            JSONArray arr = loadJsonArray(KEY_READING);
            JSONObject o = arr.optJSONObject(index);
            if (o != null) {
                o.put("read", true);
                saveJsonArray(KEY_READING, arr);
            }
        } catch (Exception ignored) { }
    }

    // ---------- Pengaturan ala Chrome ----------

    private void showSettings() {
        final String[] items = {
                "Mesin pencari",
                "Tampilan / tema",
                "Ukuran teks halaman (" + prefs.getInt(KEY_TEXT_ZOOM, 100) + "%)",
                "Halaman awal tab baru",
                "Privasi: hapus data penjelajahan",
                "Pengingat bersihkan cookies"
                        + (prefs.getBoolean(KEY_COOKIE_REMINDER, true) ? " ✓" : ""),
                "URL manifest update",
                "Laporan crash terakhir",
                "Tentang aplikasi",
        };
        dialog().setTitle("Pengaturan")
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0: showSearchEnginePicker(); break;
                        case 1: showThemePicker(); break;
                        case 2: showTextZoomPicker(); break;
                        case 3: showHomepagePicker(); break;
                        case 4: showClearBrowsingData(); break;
                        case 5: {
                            boolean now = !prefs.getBoolean(KEY_COOKIE_REMINDER, true);
                            prefs.edit().putBoolean(KEY_COOKIE_REMINDER, now)
                                    .putLong(KEY_LAST_COOKIE_REMINDER,
                                            System.currentTimeMillis())
                                    .apply();
                            showToast(now
                                    ? "Pengingat cookies aktif (sebulan sekali)"
                                    : "Pengingat cookies dimatikan", false);
                            break;
                        }
                        case 6: showManifestUrlSetting(); break;
                        case 7: showCrashReport(); break;
                        case 8: showAbout(); break;
                    }
                })
                .setNegativeButton("Tutup", null)
                .show();
    }

    /** Lihat/bagikan/hapus laporan crash lokal terakhir. */
    private void showCrashReport() {
        final String report = CrashLog.latestReport(this);
        if (report == null || report.trim().isEmpty()) {
            dialog().setTitle("Laporan crash terakhir")
                    .setMessage("Belum ada laporan crash tersimpan di "
                            + "perangkat ini. Bila aplikasi menutup sendiri "
                            + "lagi, laporan ringkasnya akan muncul di sini "
                            + "tanpa URL, token, atau data pribadi.")
                    .setPositiveButton("Mengerti", null)
                    .show();
            return;
        }
        TextView body = new TextView(this);
        body.setText(report);
        body.setTextSize(12.5f);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextColor(colText);
        body.setTextIsSelectable(true);
        body.setPadding(dp(18), dp(14), dp(18), dp(14));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        int count = CrashLog.reportCount(this);
        dialog().setTitle("Laporan crash terakhir"
                        + (count > 1 ? " (" + count + " tersimpan)" : ""))
                .setView(scroll)
                .setPositiveButton("Bagikan", (d, w) -> {
                    Intent intent = new Intent(Intent.ACTION_SEND);
                    intent.setType("text/plain");
                    intent.putExtra(Intent.EXTRA_SUBJECT,
                            "Laporan crash Estte Browser");
                    intent.putExtra(Intent.EXTRA_TEXT, report);
                    try {
                        startActivity(Intent.createChooser(intent,
                                "Bagikan laporan crash"));
                    } catch (Exception e) {
                        showToast("Tidak ada aplikasi untuk berbagi", false);
                    }
                })
                .setNeutralButton("Hapus laporan", (d, w) -> {
                    CrashLog.clearReports(this);
                    showToast("Laporan crash dihapus", false);
                })
                .setNegativeButton("Tutup", null)
                .show();
    }

    private void showTextZoomPicker() {
        final int[] zooms = {85, 100, 115, 130, 150};
        final String[] names = {"85% (kecil)", "100% (normal)", "115%",
                "130% (besar)", "150% (sangat besar)"};
        int cur = prefs.getInt(KEY_TEXT_ZOOM, 100);
        int checked = 1;
        for (int i = 0; i < zooms.length; i++) if (zooms[i] == cur) checked = i;
        dialog().setTitle("Ukuran teks halaman")
                .setSingleChoiceItems(names, checked, (d, which) -> {
                    prefs.edit().putInt(KEY_TEXT_ZOOM, zooms[which]).apply();
                    for (Tab t : tabs) if (t.webView != null) t.webView.getSettings().setTextZoom(zooms[which]);
                    d.dismiss();
                    showToast("Ukuran teks " + zooms[which] + "%", false);
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void showHomepagePicker() {
        final String[] names = {"Halaman awal Estte", "Google", "YouTube", "Wikipedia"};
        final String[] values = {"home", "https://www.google.com/",
                "https://www.youtube.com/", "https://id.wikipedia.org/"};
        String cur = prefs.getString(KEY_HOMEPAGE, "home");
        int checked = 0;
        for (int i = 0; i < values.length; i++) if (values[i].equals(cur)) checked = i;
        dialog().setTitle("Halaman awal tab baru")
                .setSingleChoiceItems(names, checked, (d, which) -> {
                    prefs.edit().putString(KEY_HOMEPAGE, values[which]).apply();
                    d.dismiss();
                    showToast("Tab baru membuka: " + names[which], false);
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void showClearBrowsingData() {
        final String[] ranges = {"1 jam terakhir", "24 jam terakhir",
                "7 hari terakhir", "Semua waktu"};
        final long[] spans = {3600_000L, 24 * 3600_000L, 7 * 24 * 3600_000L, Long.MAX_VALUE};
        dialog().setTitle("Hapus data penjelajahan")
                .setItems(ranges, (d, which) -> {
                    long cutoff = spans[which] == Long.MAX_VALUE ? 0
                            : System.currentTimeMillis() - spans[which];
                    int removed = 0;
                    JSONArray arr = loadJsonArray(KEY_HISTORY);
                    JSONArray next = new JSONArray();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o != null && o.optLong("time", 0) < cutoff) {
                            try { next.put(o); } catch (Exception ignored) { }
                        } else removed++;
                    }
                    saveJsonArray(KEY_HISTORY, next);
                    for (Tab t : tabs) if (t.webView != null) t.webView.clearHistory();
                    if (spans[which] == Long.MAX_VALUE) {
                        CookieManager cm = CookieManager.getInstance();
                        cm.removeAllCookies(null);
                        cm.flush();
                        WebStorage.getInstance().deleteAllData();
                        for (Tab t : tabs) {
                            if (t.webView != null) {
                                t.webView.clearCache(true);
                                t.webView.clearFormData();
                            }
                        }
                    }
                    showToast("Data penjelajahan dihapus (" + ranges[which]
                            + ", " + removed + " riwayat)", true);
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    // ---------- Setelan situs per domain ----------

    private boolean domainInList(String key, String host) {
        JSONArray arr = loadJsonArray(key);
        for (int i = 0; i < arr.length(); i++) {
            if (host.equals(arr.optString(i))) return true;
        }
        return false;
    }

    private boolean toggleDomainInList(String key, String host) {
        JSONArray arr = loadJsonArray(key);
        JSONArray next = new JSONArray();
        boolean found = false;
        for (int i = 0; i < arr.length(); i++) {
            String d = arr.optString(i);
            if (host.equals(d)) found = true;
            else next.put(d);
        }
        if (!found) next.put(host);
        saveJsonArray(key, next);
        return !found;
    }

    private boolean isJsDisabledDomain(String host) {
        return domainInList(KEY_JS_DISABLED, host);
    }

    private boolean isCookieBlockedDomain(String host) {
        return domainInList(KEY_COOKIE_BLOCKED, host);
    }

    private void expireCookiesForHost(String host) {
        if (host == null || host.isEmpty()) return;
        CookieManager cm = CookieManager.getInstance();
        String cookie = cm.getCookie("https://" + host + "/");
        if (cookie == null) return;
        for (String part : cookie.split(";")) {
            String name = part.trim().split("=")[0];
            if (name.isEmpty()) continue;
            for (String domain : new String[]{host, "." + host}) {
                cm.setCookie("https://" + host + "/",
                        name + "=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Max-Age=0; "
                                + "Path=/; Domain=" + domain);
            }
            cm.setCookie("https://" + host + "/",
                    name + "=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Max-Age=0; Path=/");
        }
        cm.flush();
    }

    private void showSiteSettings() {
        String url = currentPageUrl();
        if (url == null) {
            showToast("Buka situs dulu untuk setelan situs", false);
            return;
        }
        final String host = hostOf(url);
        final String[] items = {
                "Mode desktop" + (isDesktopDomain(host) ? " ✓" : ""),
                "JavaScript" + (isJsDisabledDomain(host) ? " (mati)" : " ✓"),
                "Cookies" + (isCookieBlockedDomain(host) ? " (diblokir)" : " ✓"),
                "Hapus data situs ini",
        };
        dialog().setTitle("Setelan situs — " + host)
                .setItems(items, (d, which) -> {
                    Tab t = current();
                    switch (which) {
                        case 0: toggleDesktopMode(); break;
                        case 1: {
                            boolean disabled = toggleDomainInList(KEY_JS_DISABLED, host);
                            showToast(disabled
                                    ? "JavaScript mati untuk " + host
                                    : "JavaScript aktif untuk " + host, false);
                            if (t != null && t.webView != null) {
                                t.webView.getSettings().setJavaScriptEnabled(!disabled);
                                ensureTabRunning(t);
                                t.webView.reload();
                            }
                            break;
                        }
                        case 2: {
                            boolean blocked = toggleDomainInList(KEY_COOKIE_BLOCKED, host);
                            if (blocked) expireCookiesForHost(host);
                            showToast(blocked
                                    ? "Cookies diblokir & dihapus untuk " + host
                                    : "Cookies diizinkan untuk " + host, true);
                            break;
                        }
                        case 3:
                            eraseSiteTraces(host, true, true, true, true, false);
                            break;
                    }
                })
                .setNegativeButton("Tutup", null)
                .show();
    }

    // ---------- Pencarian suara & QR (tanpa izin berbahaya) ----------

    private void voiceSearch() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID");
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Ucapkan pencarian atau alamat");
        try {
            startActivityForResult(intent, REQ_VOICE_SEARCH);
        } catch (Exception e) {
            showToast("Pencarian suara tidak tersedia di perangkat ini", true);
        }
    }

    private void scanQr() {
        // Tanpa izin kamera: serahkan ke aplikasi pemindai yang terpasang.
        Intent intent = new Intent("com.google.zxing.client.android.SCAN");
        intent.putExtra("SCAN_MODE", "QR_CODE_MODE");
        try {
            startActivityForResult(intent, REQ_QR_SCAN);
        } catch (Exception e) {
            showToast("Tidak ada aplikasi pemindai QR terpasang; "
                    + "Estte tidak meminta izin kamera", true);
        }
    }


    // ---------- Terjemahan & mode baca ----------

    private void translatePage() {
        Tab t = current();
        if (t == null || t.isHome || t.currentUrl == null) {
            showToast("Buka halaman dulu untuk diterjemahkan", false);
            return;
        }
        final String url = t.currentUrl;
        dialog().setTitle("Terjemahkan halaman?")
                .setMessage("Halaman dibuka lewat Google Translate versi web, "
                        + "jadi alamat halaman ini dikirim ke layanan tersebut. "
                        + "Hanya terjadi saat Anda menekan tombol ini.")
                .setPositiveButton("Terjemahkan", (d, w) -> {
                    try {
                        String translated = "https://translate.google.com/translate"
                                + "?sl=auto&tl=id&u=" + URLEncoder.encode(url, "UTF-8");
                        newTab(false);
                        loadInCurrent(translated);
                    } catch (Exception e) {
                        showToast("Gagal membuka terjemahan", false);
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void readerMode() {
        Tab t = current();
        if (t == null || t.isHome || t.webView == null) {
            showToast("Buka halaman dulu untuk mode baca", false);
            return;
        }
        String js = "(function(){var out=[];var seen={};"
                + "var els=document.querySelectorAll('article p, main p, p, h1, h2, h3, li');"
                + "for(var i=0;i<els.length;i++){var txt=(els[i].innerText||'').trim();"
                + "if(txt.length>=40 && !seen[txt]){seen[txt]=1;out.push(txt);}}"
                + "return (document.title||'')+'\\n\\n'+out.join('\\n\\n');})()";
        t.webView.evaluateJavascript(js, value -> {
            String text = "";
            try {
                text = new JSONObject("{\"v\":" + value + "}").optString("v", "");
            } catch (Exception ignored) { }
            if (text.trim().length() < 80) {
                showToast("Teks utama tidak ditemukan di halaman ini", true);
                return;
            }
            if (text.length() > 60000) text = text.substring(0, 60000) + "\n\u2026";
            TextView body = new TextView(this);
            body.setText(text);
            body.setTextSize(17.5f);
            body.setTypeface(Typeface.SERIF);
            body.setLineSpacing(dp(5), 1.22f);
            body.setTextColor(colText);
            body.setTextIsSelectable(true);
            body.setPadding(dp(24), dp(22), dp(24), dp(22));
            body.setBackground(roundedBg(colSheet, 24, colCardStroke));
            body.setElevation(dp(2));
            LinearLayout wrap = new LinearLayout(this);
            wrap.setOrientation(LinearLayout.VERTICAL);
            wrap.setPadding(dp(14), dp(14), dp(14), dp(14));
            wrap.addView(body);
            ScrollView scroll = new ScrollView(this);
            scroll.setBackground(makeElegantBackground());
            scroll.addView(wrap);
            dialog().setTitle("Mode baca")
                    .setView(scroll)
                    .setPositiveButton("Tutup", null)
                    .show();
        });
    }

    // ---------- Ekspor/impor bookmark ----------

    private void exportBookmarks() {
        if (isIncognito()) {
            showToast("Mode samaran tidak menyimpan bookmark", false);
            return;
        }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE,
                "estte-bookmark-" + profileName(profileIndex()) + ".json");
        try {
            startActivityForResult(intent, REQ_EXPORT_BOOKMARKS);
        } catch (Exception e) {
            showToast("Tidak ada aplikasi pemilih berkas", false);
        }
    }

    private void importBookmarks() {
        if (isIncognito()) {
            showToast("Mode samaran tidak menyimpan bookmark", false);
            return;
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        try {
            startActivityForResult(intent, REQ_IMPORT_BOOKMARKS);
        } catch (Exception e) {
            showToast("Tidak ada aplikasi pemilih berkas", false);
        }
    }

    private void writeBookmarksTo(Uri uri) {
        try {
            JSONArray arr = loadJsonArray(KEY_BOOKMARKS);
            java.io.OutputStream out = getContentResolver().openOutputStream(uri);
            if (out == null) throw new Exception("tidak bisa membuka berkas tujuan");
            try {
                out.write(arr.toString(2).getBytes("UTF-8"));
            } finally {
                out.close();
            }
            showToast(arr.length() + " bookmark diekspor", false);
        } catch (Exception e) {
            showToast("Ekspor bookmark gagal", false);
        }
    }

    private void readBookmarksFrom(Uri uri) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) throw new Exception("tidak bisa membuka berkas");
            BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null && sb.length() < 2000000) {
                sb.append(line);
            }
            r.close();
            JSONArray incoming = new JSONArray(sb.toString());
            JSONArray cur = loadJsonArray(KEY_BOOKMARKS);
            Set<String> existing = new HashSet<>();
            for (int i = 0; i < cur.length(); i++) {
                JSONObject o = cur.optJSONObject(i);
                if (o != null) existing.add(o.optString("url"));
            }
            int added = 0, skipped = 0;
            for (int i = 0; i < incoming.length() && cur.length() < 500; i++) {
                JSONObject o = incoming.optJSONObject(i);
                if (o == null) { skipped++; continue; }
                String url = o.optString("url", "").trim();
                if (!url.toLowerCase(Locale.US).startsWith("https://")
                        || existing.contains(url)) {
                    skipped++;
                    continue;
                }
                JSONObject clean = new JSONObject();
                String title = o.optString("title", url);
                clean.put("title", title.length() > 200 ? title.substring(0, 200) : title);
                clean.put("url", url);
                clean.put("time", System.currentTimeMillis());
                cur.put(clean);
                existing.add(url);
                added++;
            }
            saveJsonArray(KEY_BOOKMARKS, cur);
            showToast(added + " bookmark diimpor ke "
                    + profileName(profileIndex())
                    + (skipped > 0 ? ", " + skipped + " dilewati" : ""), true);
        } catch (Exception e) {
            showToast("Berkas bookmark tidak valid", true);
        }
    }

    private int installedVersionCode() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return (int) info.getLongVersionCode();
            }
            return info.versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    private String installedVersionName() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            return info.versionName == null ? "?" : info.versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    private void showAbout() {
        dialog()
                .setTitle("Tentang Estte Browser")
                .setMessage("Versi saat ini: v" + installedVersionName()
                        + " (versionCode " + installedVersionCode() + ")\n"
                        + "Profil aktif: " + profileName(profileIndex()) + "\n\n"
                        + "Multi-akun: tiap profil (1-" + MAX_PROFILES + ") punya "
                        + "cookies, sesi login, riwayat, dan bookmark sendiri yang "
                        + "terpisah. Tab di dalam satu profil berbagi akun profil itu; "
                        + "antarprofil tidak saling terhubung.\n\n"
                        + "Keamanan:\n"
                        + "• Hanya koneksi HTTPS; HTTP dinaikkan ke HTTPS\n"
                        + "• Sertifikat SSL bermasalah selalu dibatalkan\n"
                        + "• Tautan file/javascript/data diblokir\n"
                        + "• Unduhan dan membuka aplikasi lain minta konfirmasi\n"
                        + "• Bookmark, riwayat, dan pengaturan hanya tersimpan lokal\n"
                        + "• Tanpa analytics dan tanpa pelacakan\n"
                        + "• Cookies hanya tersimpan di HP ini agar login awet; "
                        + "hapus lewat menu Hapus cookies & cache\n\n"
                        + "Baru di v1.6: bilah alamat atas diperbaiki (sebelumnya "
                        + "tidak bisa diketik), saran lokal dari riwayat/bookmark, "
                        + "cari di halaman, bagikan/salin tautan, pintasan Layar "
                        + "utama, halaman Unduhan, buka lagi tab tertutup, grup "
                        + "tab, pencarian riwayat/bookmark, Pengaturan ala Chrome, "
                        + "setelan situs per domain, daftar bacaan, pencarian "
                        + "suara, dan pindai QR lewat aplikasi pemindai. "
                        + "Ekstensi Chrome dan sinkronisasi akun Google tidak "
                        + "tersedia di WebView Android.\n\n"
                        + "Baru di v1.5: halaman awal kini seperti browser umum, "
                        + "dengan pintasan Google, YouTube, Wikipedia, dan Berita. "
                        + "Situs favorit Anda tetap bisa dibuka lewat bilah alamat "
                        + "dan disimpan sebagai bookmark sendiri. Menu Hapus jejak "
                        + "situs tertentu menghapus riwayat, tab, cookies, dan data "
                        + "situs satu domain pilihan di profil aktif.\n\n"
                        + "Font teks loading: Kalam Bold oleh Indian Type Foundry, "
                        + "lisensi SIL Open Font License 1.1.\n\n"
                        + "Update: aplikasi dapat memeriksa manifest update lewat HTTPS "
                        + "dan menawarkan popup update. Izin install aplikasi dipakai "
                        + "hanya untuk memasang update Estte Browser yang Anda setujui; "
                        + "Android menolak update bila tanda tangannya berbeda dari "
                        + "versi terpasang.")
                .setPositiveButton("Mengerti", null)
                .show();
    }

    private void confirmClearCookies() {
        dialog()
                .setTitle("Hapus cookies & cache " + profileName(profileIndex()) + "?")
                .setMessage("Semua sesi login di profil " + profileName(profileIndex())
                        + " di semua situs akan keluar dan harus login ulang. "
                        + "Profil lain tidak terpengaruh.")
                .setPositiveButton("Hapus", (d, w) -> {
                    CookieManager cm = CookieManager.getInstance();
                    cm.removeAllCookies(null);
                    cm.flush();
                    WebStorage.getInstance().deleteAllData();
                    for (Tab t : tabs) {
                        if (t.webView != null) {
                            t.webView.clearCache(true);
                            t.webView.clearFormData();
                        }
                    }
                    showToast("Cookies & cache " + profileName(profileIndex()) + " dihapus", false);
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    // ---------- Update dengan popup ----------

    private String manifestUrl() {
        if (!prefs.contains(KEY_MANIFEST_URL)) return DEFAULT_MANIFEST_URL;
        return prefs.getString(KEY_MANIFEST_URL, "").trim();
    }

    private void showManifestUrlSetting() {
        final EditText input = new EditText(this);
        input.setHint("https://contoh.com/update.json");
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setText(manifestUrl());
        input.setSelectAllOnFocus(true);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(20), dp(8), dp(20), 0);
        wrap.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog()
                .setTitle("URL manifest update")
                .setMessage("Secara bawaan aplikasi memeriksa update dari "
                        + "repository GitHub Estte Browser. URL di sini boleh "
                        + "diganti bila perlu. Kosongkan untuk menonaktifkan "
                        + "cek update otomatis.")
                .setView(wrap)
                .setPositiveButton("Simpan", (d, w) -> {
                    String url = input.getText().toString().trim();
                    if (!url.isEmpty() && !url.toLowerCase().startsWith("https://")) {
                        showToast("URL manifest harus HTTPS", true);
                        return;
                    }
                    prefs.edit()
                            .putString(KEY_MANIFEST_URL, url)
                            .remove(KEY_LAST_UPDATE_CHECK)
                            .apply();
                    showToast(url.isEmpty()
                            ? "Cek update otomatis dimatikan"
                            : "URL manifest disimpan", false);
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void maybeAutoCheckUpdate() {
        String url = manifestUrl();
        if (url.isEmpty()) return;
        long last = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L);
        if (System.currentTimeMillis() - last < UPDATE_CHECK_INTERVAL_MS) return;
        checkUpdate(false);
    }

    private void checkUpdate(final boolean manual) {
        final String manifestUrl = manifestUrl();
        if (manifestUrl.isEmpty()) {
            if (manual) {
                showToast("URL manifest update belum diatur (menu titik tiga, lalu URL manifest update)", true);
            }
            return;
        }
        if (!manifestUrl.toLowerCase().startsWith("https://")) {
            if (manual) {
                showToast("URL manifest harus HTTPS", true);
            }
            return;
        }
        if (updateCheckInFlight) return;
        updateCheckInFlight = true;
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, System.currentTimeMillis()).apply();
        new Thread(() -> {
            try {
                String body = fetchHttpsText(manifestUrl);
                JSONObject manifest = new JSONObject(body);
                final int remoteCode = manifest.optInt("versionCode", 0);
                final String remoteName = manifest.optString("versionName", "");
                final String apkUrl = manifest.optString("apkUrl", "");
                final String encoding = manifest.optString("encoding", "");
                final String sha256 = manifest.optString("sha256", "");
                final String changelog = manifest.optString("changelog", "");
                final boolean mandatory = manifest.optBoolean("mandatory", false);
                runOnUiThread(() -> {
                    updateCheckInFlight = false;
                    if (isFinishing() || isDestroyed()) return;
                    if (remoteCode > installedVersionCode()) {
                        int skipped = prefs.getInt(KEY_SKIPPED_VERSION, 0);
                        if (!manual && !mandatory && remoteCode == skipped) return;
                        showUpdatePopup(remoteCode, remoteName, apkUrl, changelog, mandatory, encoding, sha256);
                    } else if (manual) {
                        showToast("Sudah versi terbaru (v"
                                + installedVersionName() + ")", false);
                    }
                });
            } catch (Exception e) {
                updateCheckInFlight = false;
                if (manual) {
                    runOnUiThread(() -> showToast("Gagal memeriksa update", false));
                }
            }
        }).start();
    }

    private String fetchHttpsText(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);
        conn.setRequestProperty("Accept", "application/json");
        try {
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
                if (sb.length() > 262144) throw new Exception("manifest terlalu besar");
            }
            reader.close();
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }

    private void showUpdatePopup(final int remoteCode, String remoteName,
            final String apkUrl, String changelog, boolean mandatory,
            final String encoding, final String sha256) {
        String versionLabel = remoteName.isEmpty() ? ("versionCode " + remoteCode)
                : ("v" + remoteName);
        String message = "Versi terpasang: v" + installedVersionName() + "\n\n"
                + "Rincian update:\n"
                + (changelog == null || changelog.trim().isEmpty()
                        ? "(tidak ada rincian)" : changelog);
        AlertDialog.Builder builder = dialog()
                .setTitle("Update tersedia: Estte Browser " + versionLabel)
                .setMessage(message)
                .setPositiveButton("Update sekarang", (d, w) -> downloadAndInstall(apkUrl, encoding, sha256))
                .setNegativeButton("Nanti", null);
        if (!mandatory) {
            builder.setNeutralButton("Lewati versi ini", (d, w) ->
                    prefs.edit().putInt(KEY_SKIPPED_VERSION, remoteCode).apply());
        }
        AlertDialog dialog = builder.create();
        dialog.setCancelable(!mandatory);
        dialog.setCanceledOnTouchOutside(!mandatory);
        if (!isFinishing() && !isDestroyed()) {
            try { dialog.show(); } catch (Exception ignored) { }
        }
    }

    private void downloadAndInstall(final String apkUrl, final String encoding, final String sha256) {
        if (apkUrl == null || !apkUrl.toLowerCase().startsWith("https://")) {
            showToast("URL APK update harus HTTPS", true);
            return;
        }
        // Dialog unduhan update memakai bilah SkewLoader yang sama.
        final SkewLoaderView updateLoader = new SkewLoaderView(this);
        updateLoader.setDark(darkTheme);
        updateLoader.setShowText(true);
        updateLoader.setTextSizeDp(24);
        updateLoader.setBarHeightDp(18);
        updateLoader.setIndeterminate();
        final TextView updatePct = new TextView(this);
        updatePct.setText("Mengunduh Estte Browser…");
        updatePct.setTextColor(colText);
        updatePct.setGravity(Gravity.CENTER);
        LinearLayout updateBox = new LinearLayout(this);
        updateBox.setOrientation(LinearLayout.VERTICAL);
        updateBox.setPadding(dp(24), dp(16), dp(24), dp(8));
        updateBox.addView(updateLoader, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(76)));
        updateBox.addView(updatePct);
        final AlertDialog progress = dialog()
                .setTitle("Mengunduh update")
                .setView(updateBox)
                .setCancelable(false)
                .create();
        progress.setCanceledOnTouchOutside(false);
        if (isFinishing() || isDestroyed()) return;
        try { progress.show(); } catch (Exception e) { return; }

        // Update mandiri: apkUrl boleh menunjuk berkas .b64 (base64 APK)
        // yang bisa diunggah lewat connector GitHub tanpa unggahan manual.
        String urlPath = apkUrl;
        int queryAt = urlPath.indexOf('?');
        if (queryAt >= 0) urlPath = urlPath.substring(0, queryAt);
        final boolean base64 = "base64".equalsIgnoreCase(
                encoding == null ? "" : encoding.trim())
                || urlPath.toLowerCase(Locale.US).endsWith(".b64");
        final String expectedSha = sha256 == null ? "" : sha256.trim().toLowerCase(Locale.US);

        new Thread(() -> {
            File out = null;
            File temp = null;
            try {
                File dir = new File(getCacheDir(), "updates");
                if (!dir.exists()) dir.mkdirs();
                out = new File(dir, "EstteBrowser-update.apk");
                temp = new File(dir, base64
                        ? "EstteBrowser-update.apk.b64" : "EstteBrowser-update.tmp");
                HttpURLConnection conn =
                        (HttpURLConnection) new URL(apkUrl).openConnection();
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                try {
                    int code = conn.getResponseCode();
                    if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
                    int total = conn.getContentLength();
                    InputStream in = conn.getInputStream();
                    FileOutputStream fos = new FileOutputStream(temp);
                    byte[] buffer = new byte[8192];
                    long downloaded = 0;
                    int read;
                    int lastPct = -1;
                    while ((read = in.read(buffer)) != -1) {
                        downloaded += read;
                        if (downloaded > 64L * 1024 * 1024) {
                            throw new Exception("berkas update terlalu besar");
                        }
                        fos.write(buffer, 0, read);
                        if (total > 0) {
                            final int pct = (int) (downloaded * 100 / total);
                            if (pct != lastPct) {
                                lastPct = pct;
                                runOnUiThread(() -> {
                                    updateLoader.setProgress(pct);
                                    updatePct.setText(
                                            "Mengunduh Estte Browser… " + pct + "%");
                                });
                            }
                        }
                    }
                    fos.close();
                    in.close();
                } finally {
                    conn.disconnect();
                }
                // Decode base64 (bila perlu) sambil menghitung SHA-256 APK.
                runOnUiThread(() -> updatePct.setText("Memeriksa berkas update…"));
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                InputStream raw = new FileInputStream(temp);
                InputStream decoded = base64
                        ? java.util.Base64.getMimeDecoder().wrap(raw) : raw;
                FileOutputStream apkOut = new FileOutputStream(out);
                byte[] buffer = new byte[8192];
                int read;
                while ((read = decoded.read(buffer)) != -1) {
                    apkOut.write(buffer, 0, read);
                    digest.update(buffer, 0, read);
                }
                apkOut.close();
                decoded.close();
                temp.delete();
                StringBuilder hex = new StringBuilder();
                for (byte b : digest.digest()) {
                    hex.append(String.format(Locale.US, "%02x", b & 0xff));
                }
                if (!expectedSha.isEmpty() && !expectedSha.equals(hex.toString())) {
                    out.delete();
                    runOnUiThread(() -> {
                        dismissQuietly(progress);
                        showToast("Update dibatalkan: berkas tidak cocok "
                                + "(SHA-256 berbeda). Coba lagi nanti.", true);
                    });
                    return;
                }
                final File ready = out;
                runOnUiThread(() -> {
                    dismissQuietly(progress);
                    if (!isFinishing() && !isDestroyed()) installApk(ready);
                });
            } catch (Exception e) {
                if (temp != null) temp.delete();
                if (out != null) out.delete();
                runOnUiThread(() -> {
                    dismissQuietly(progress);
                    showToast("Unduhan update gagal", true);
                });
            }
        }).start();
    }

    private void dismissQuietly(Dialog d) {
        try { if (d != null && d.isShowing()) d.dismiss(); }
        catch (Exception ignored) { }
    }

    private void installApk(File apk) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !getPackageManager().canRequestPackageInstalls()) {
            showToast("Izinkan Estte Browser memasang aplikasi, lalu ketuk Update lagi", true);
            try {
                Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName()));
                startActivity(settings);
            } catch (Exception e) {
                showToast("Tidak bisa membuka pengaturan izin install", false);
            }
            return;
        }
        try {
            Uri uri = UpdateFileProvider.uriForFile(this, apk);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            showToast("Tidak bisa membuka installer Android", true);
        }
    }

    // ---------- Lain-lain ----------

    private void hideKeyboard() {
        InputMethodManager imm =
                (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(addressBar.getWindowToken(), 0);
        addressBar.clearFocus();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_VOICE_SEARCH && resultCode == RESULT_OK && data != null) {
            java.util.ArrayList<String> results =
                    data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) navigate(results.get(0));
            return;
        }
        if (requestCode == REQ_QR_SCAN && resultCode == RESULT_OK && data != null) {
            String contents = data.getStringExtra("SCAN_RESULT");
            if (contents != null && !contents.trim().isEmpty()) navigate(contents.trim());
            return;
        }
        if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            if (requestCode == REQ_EXPORT_BOOKMARKS) {
                writeBookmarksTo(data.getData());
                return;
            }
            if (requestCode == REQ_IMPORT_BOOKMARKS) {
                readBookmarksFrom(data.getData());
                return;
            }
        }
        if (requestCode == REQ_FILE_CHOOSER && filePathCallback != null) {
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    results = new Uri[count];
                    for (int i = 0; i < count; i++) {
                        results[i] = data.getClipData().getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
            }
            try { filePathCallback.onReceiveValue(results); }
            catch (Exception ignored) { }
            filePathCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (findBar != null && findBar.getVisibility() == View.VISIBLE) {
            closeFindBar();
            return;
        }
        if (addressBar.hasFocus() || (homeSearchBox != null && homeSearchBox.hasFocus())) {
            cancelOmniboxEdit();
            return;
        }
        Tab t = current();
        if (t != null && !t.isHome && t.webView != null && t.webView != null && t.webView.canGoBack()) {
            t.webView.goBack();
        } else if (tabs.size() > 1) {
            closeTab(currentTab);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleViewIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        powerSaver = safeMode || isPowerSaverNow();
        if (pageLoader != null) pageLoader.setPowerSaver(powerSaver);
        try {
            // HANYA tab aktif yang dilanjutkan. Dulu resumeTimers()
            // dipanggil untuk SEMUA tab: timer JS seluruh tab latar
            // hidup lagi setiap aplikasi kembali ke depan (panas).
            Tab t = current();
            if (t != null && t.webView != null && !t.isHome) {
                t.webView.resumeTimers();
                t.webView.onResume();
            }
            freezeExcessTabs();
        } catch (Exception ignored) { }
        refreshProfileUi();
    }

    @Override
    protected void onPause() {
        // Aplikasi ke latar / profil lain dibuka: bekukan semua tab
        // non-aktif (WebView dihancurkan), jeda tab aktif + timernya,
        // hentikan animasi dan panel saran. Tidak ada JS/media/timer
        // yang berjalan di latar.
        try {
            Tab cur = current();
            for (Tab t : tabs) {
                if (t != cur) freezeTab(t);
            }
            if (cur != null && cur.webView != null) {
                cur.webView.onPause();
                cur.webView.pauseTimers();
            }
        } catch (Exception ignored) { }
        if (pageLoader != null) pageLoader.stop();
        hideSuggestions();
        if (toastView != null) toastView.animate().cancel();
        CookieManager.getInstance().flush();
        saveTabs();
        super.onPause();
    }

    private float gestureDownX, gestureDownY;
    private boolean gestureFired;

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        int w = getWindow().getDecorView().getWidth();
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                gestureDownX = ev.getX();
                gestureDownY = ev.getY();
                gestureFired = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (!gestureFired) {
                    float dx = ev.getX() - gestureDownX;
                    float dy = ev.getY() - gestureDownY;
                    Tab t = current();
                    int toolbarBottom = toolbarView == null ? dp(64)
                            : toolbarView.getBottom();
                    if (!addressBar.hasFocus() && gestureDownY <= toolbarBottom && Math.abs(dx) > dp(70)
                            && Math.abs(dx) > Math.abs(dy) * 1.6f) {
                        // Geser pada toolbar: pindah tab.
                        gestureFired = true;
                        int next = currentTab + (dx < 0 ? 1 : -1);
                        if (next >= 0 && next < tabs.size()) switchToTab(next);
                        return true;
                    }
                    if (t != null && !t.isHome && gestureDownY > toolbarBottom) {
                        if (gestureDownX < dp(24) && dx > dp(80)
                                && Math.abs(dx) > Math.abs(dy) * 1.6f
                                && t.webView != null && t.webView.canGoBack()) {
                            gestureFired = true;
                            t.webView.goBack();
                            return true;
                        }
                        if (gestureDownX > w - dp(24) && dx < -dp(80)
                                && Math.abs(dx) > Math.abs(dy) * 1.6f
                                && t.webView != null && t.webView.canGoForward()) {
                            gestureFired = true;
                            t.webView.goForward();
                            return true;
                        }
                        if (!pageLoading && dy > dp(110)
                                && Math.abs(dy) > Math.abs(dx) * 1.6f
                                && gestureDownY < toolbarBottom + dp(140)
                                && t.webView != null && t.webView.getScrollY() <= 0) {
                            // Pull-to-refresh: hanya tarikan sungguhan dari
                            // dekat atas saat halaman tidak sedang dimuat,
                            // agar tidak terpicu saat scroll/mengetik dan
                            // tidak menumpuk indikator kedua.
                            gestureFired = true;
                            showTransientLoader();
                            reloadCurrent();
                            return true;
                        }
                    }
                }
                break;
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    protected void onDestroy() {
        if (rootFrame != null) {
            rootFrame.removeCallbacks(hideToast);
            rootFrame.removeCallbacks(saveTabsRunnable);
            rootFrame.removeCallbacks(suggestionsRunnable);
        }
        if (pageLoader != null) { pageLoader.stop(); pageLoader.removeCallbacks(null); }
        if (splashOverlay != null) splashOverlay.removeCallbacks(null);
        if (toastView != null) toastView.animate().cancel();
        for (Dialog d : new java.util.ArrayList<>(openDialogs)) {
            dismissQuietly(d);
        }
        openDialogs.clear();
        if (filePathCallback != null) {
            try { filePathCallback.onReceiveValue(null); } catch (Exception ignored) { }
            filePathCallback = null;
        }
        if (isIncognito()) clearIncognitoData();
        for (Tab t : tabs) { destroyWebView(t.webView); t.webView = null; }
        cachedSuggestionSources = null;
        cachedSuggestionRaw = null;
        tabs.clear();
        super.onDestroy();
    }
}

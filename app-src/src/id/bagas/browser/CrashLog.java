package id.bagas.browser;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.os.Process;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Pencatat crash lokal yang aman (v2.4).
 *
 * Menulis laporan ringkas ke penyimpanan internal aplikasi
 * (files/crash-reports) tanpa URL, token, isi halaman, atau data
 * pribadi: hanya waktu, versi aplikasi, nomor profil, thread, model
 * perangkat, dan stack trace terbatas yang pesannya disanitasi.
 * Laporan dibatasi 5 berkas terakhir dan bisa dilihat/dibagikan/
 * dihapus dari Pengaturan -> Laporan crash terakhir.
 *
 * Waktu crash dicatat terpisah untuk mode aman pemulihan: dua crash
 * dalam 10 menit membuat pembukaan berikutnya masuk mode aman
 * (animasi/background mati, tab pulihan tidak dimuat otomatis).
 */
final class CrashLog {

    private static final String DIR_NAME = "crash-reports";
    private static final String TIMES_NAME = "crash-times.txt";
    private static final int MAX_REPORTS = 5;
    private static final int MAX_REPORT_CHARS = 16000;
    private static final int MAX_FRAMES = 80;
    static final long SAFE_MODE_WINDOW_MS = 10L * 60L * 1000L;

    private static boolean installed;
    private static File dir;
    private static int profileIndex = 1;
    private static String versionLabel = "?";

    private CrashLog() { }

    /** Pasang handler sekali per proses; diteruskan ke handler bawaan. */
    static synchronized void install(Context context, int profile) {
        if (installed || context == null) return;
        installed = true;
        profileIndex = profile;
        try {
            dir = new File(context.getFilesDir(), DIR_NAME);
            PackageInfo info = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0);
            long code = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? info.getLongVersionCode() : info.versionCode;
            versionLabel = "v" + info.versionName + " (versionCode " + code + ")";
        } catch (Throwable ignored) {
            // Pencatat tidak boleh menjadi penyebab crash baru.
        }
        final Thread.UncaughtExceptionHandler previous =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                writeReport("crash", thread, error);
                recordCrashTime();
            } catch (Throwable ignored) {
                // Abaikan: handler bawaan tetap harus berjalan.
            }
            if (previous != null) {
                previous.uncaughtException(thread, error);
            } else {
                Process.killProcess(Process.myPid());
                System.exit(10);
            }
        });
    }

    /** Catat kejadian non-fatal penting (mis. renderer WebView mati). */
    static void recordEvent(String kind, String detail) {
        try {
            writeReport(kind, Thread.currentThread(),
                    new RuntimeException(detail == null ? kind : detail));
            recordCrashTime();
        } catch (Throwable ignored) { }
    }

    private static File ensureDir() {
        if (dir == null) return null;
        if (!dir.exists()) dir.mkdirs();
        return dir.isDirectory() ? dir : null;
    }

    private static synchronized void writeReport(String kind, Thread thread,
            Throwable error) {
        File d = ensureDir();
        if (d == null) return;
        long now = System.currentTimeMillis();
        String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",
                Locale.US).format(new Date(now));
        StringBuilder sb = new StringBuilder();
        sb.append("Estte Browser — laporan crash\n");
        sb.append("Waktu: ").append(stamp).append('\n');
        sb.append("Jenis: ").append(kind).append('\n');
        sb.append("Versi: ").append(versionLabel).append('\n');
        sb.append("Profil: ").append(profileIndex == 0
                ? "Samaran" : String.valueOf(profileIndex)).append('\n');
        sb.append("Thread: ").append(thread == null ? "?"
                : sanitize(thread.getName())).append('\n');
        sb.append("Perangkat: ").append(Build.MANUFACTURER).append(' ')
                .append(Build.MODEL).append(" (Android ")
                .append(Build.VERSION.RELEASE).append(", API ")
                .append(Build.VERSION.SDK_INT).append(")\n\n");
        appendThrowable(sb, error, 0);
        String text = sb.toString();
        if (text.length() > MAX_REPORT_CHARS) {
            text = text.substring(0, MAX_REPORT_CHARS) + "\n…(dipotong)\n";
        }
        String name = "crash-" + now + "-p" + profileIndex
                + "-" + Process.myPid() + ".txt";
        File out = new File(d, name);
        try (FileOutputStream fos = new FileOutputStream(out)) {
            fos.write(text.getBytes(StandardCharsets.UTF_8));
            fos.flush();
        } catch (Throwable ignored) {
            return;
        }
        pruneReports(d);
    }

    private static void appendThrowable(StringBuilder sb, Throwable error,
            int depth) {
        if (error == null || depth > 4) return;
        if (depth > 0) sb.append("Caused by: ");
        sb.append(error.getClass().getName());
        String msg = sanitize(error.getMessage());
        if (!msg.isEmpty()) sb.append(": ").append(msg);
        sb.append('\n');
        StackTraceElement[] frames = error.getStackTrace();
        int limit = Math.min(frames.length, MAX_FRAMES);
        for (int i = 0; i < limit; i++) {
            StackTraceElement f = frames[i];
            sb.append("  at ").append(f.getClassName()).append('.')
                    .append(f.getMethodName()).append('(')
                    .append(f.getFileName() == null ? "?" : f.getFileName())
                    .append(':').append(f.getLineNumber()).append(")\n");
        }
        if (frames.length > limit) {
            sb.append("  … ").append(frames.length - limit)
                    .append(" frame lagi\n");
        }
        appendThrowable(sb, error.getCause(), depth + 1);
    }

    private static final Pattern URL_PATTERN =
            Pattern.compile("(?i)\\b[a-z][a-z0-9+.-]*://\\S+");
    private static final Pattern LONG_TOKEN =
            Pattern.compile("\\b[A-Za-z0-9_\\-]{24,}\\b");
    private static final Pattern KEY_VALUE = Pattern.compile(
            "(?i)\\b(token|password|passwd|secret|code|otp|auth|session|"
                    + "api[_-]?key)\\s*[=:]\\s*\\S+");

    /** Hapus URL/token/nilai sensitif dari teks laporan. */
    static String sanitize(String text) {
        if (text == null) return "";
        String s = text;
        s = URL_PATTERN.matcher(s).replaceAll("[url]");
        s = KEY_VALUE.matcher(s).replaceAll("$1=[disembunyikan]");
        s = LONG_TOKEN.matcher(s).replaceAll("[token]");
        if (s.length() > 500) s = s.substring(0, 500) + "…";
        return s;
    }

    private static void pruneReports(File d) {
        File[] files = reportFiles(d);
        for (int i = MAX_REPORTS; i < files.length; i++) {
            try { files[i].delete(); } catch (Throwable ignored) { }
        }
    }

    /** Berkas laporan, terbaru dulu. */
    private static File[] reportFiles(File d) {
        File[] files = d.listFiles((dir, name) ->
                name.startsWith("crash-") && name.endsWith(".txt"));
        if (files == null) return new File[0];
        Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(),
                a.lastModified()));
        return files;
    }

    /** Isi laporan crash terakhir, atau null bila belum ada. */
    static String latestReport(Context context) {
        try {
            File d = new File(context.getFilesDir(), DIR_NAME);
            if (!d.isDirectory()) return null;
            File[] files = reportFiles(d);
            if (files.length == 0) return null;
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(
                    new FileInputStream(files[0]), StandardCharsets.UTF_8))) {
                char[] buf = new char[4096];
                int n;
                while ((n = r.read(buf)) != -1
                        && sb.length() < MAX_REPORT_CHARS) {
                    sb.append(buf, 0, n);
                }
            }
            return sb.toString();
        } catch (Throwable e) {
            return null;
        }
    }

    static int reportCount(Context context) {
        try {
            File d = new File(context.getFilesDir(), DIR_NAME);
            return d.isDirectory() ? reportFiles(d).length : 0;
        } catch (Throwable e) {
            return 0;
        }
    }

    /** Hapus semua laporan + catatan waktu crash. */
    static void clearReports(Context context) {
        try {
            File d = new File(context.getFilesDir(), DIR_NAME);
            if (d.isDirectory()) {
                File[] files = d.listFiles();
                if (files != null) {
                    for (File f : files) {
                        try { f.delete(); } catch (Throwable ignored) { }
                    }
                }
            }
        } catch (Throwable ignored) { }
    }

    // ---------- Mode aman pemulihan ----------

    private static File timesFile() {
        File d = ensureDir();
        return d == null ? null : new File(d, TIMES_NAME);
    }

    private static synchronized void recordCrashTime() {
        File f = timesFile();
        if (f == null) return;
        long now = System.currentTimeMillis();
        List<Long> times = readTimes(f);
        times.add(now);
        writeTimes(f, times, now);
    }

    private static List<Long> readTimes(File f) {
        List<Long> times = new ArrayList<>();
        if (f == null || !f.exists()) return times;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                new FileInputStream(f), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                try { times.add(Long.parseLong(line.trim())); }
                catch (Exception ignored) { }
            }
        } catch (Throwable ignored) { }
        Collections.sort(times);
        return times;
    }

    private static void writeTimes(File f, List<Long> times, long now) {
        StringBuilder sb = new StringBuilder();
        int kept = 0;
        for (int i = times.size() - 1; i >= 0 && kept < 10; i--) {
            long t = times.get(i);
            if (now - t > SAFE_MODE_WINDOW_MS) break;
            sb.insert(0, t + "\n");
            kept++;
        }
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            fos.flush();
        } catch (Throwable ignored) { }
    }

    /**
     * True bila dua crash terjadi dalam jendela singkat. Sekali mode
     * aman dipakai, catatan waktu dibersihkan agar pembukaan berikutnya
     * kembali normal kecuali crash lagi.
     */
    static synchronized boolean consumeSafeMode(Context context) {
        try {
            File d = new File(context.getFilesDir(), DIR_NAME);
            if (!d.isDirectory()) return false;
            File f = new File(d, TIMES_NAME);
            long now = System.currentTimeMillis();
            int recent = 0;
            for (long t : readTimes(f)) {
                if (now - t <= SAFE_MODE_WINDOW_MS && t <= now) recent++;
            }
            if (recent >= 2) {
                try { f.delete(); } catch (Throwable ignored) { }
                return true;
            }
            return false;
        } catch (Throwable e) {
            return false;
        }
    }
}

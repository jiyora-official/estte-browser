package id.bagas.browser;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Penyedia berkas khusus update: hanya menyajikan APK hasil unduhan update
 * dari folder cache internal "updates", hanya-baca, dan hanya lewat izin
 * URI sementara yang diberikan ke installer Android. Tidak diekspor.
 */
public class UpdateFileProvider extends ContentProvider {

    public static final String AUTHORITY = "id.bagas.browser.fileprovider";

    public static Uri uriForFile(Context context, File file) {
        return new Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .appendPath(file.getName())
                .build();
    }

    /** URI hanya-baca untuk berkas di folder unduhan khusus aplikasi. */
    public static Uri uriForDownload(Context context, File file) {
        return new Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .appendPath("downloads")
                .appendPath(file.getName())
                .build();
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    private File resolve(Uri uri) throws FileNotFoundException {
        String name = uri.getLastPathSegment();
        if (name == null || name.contains("/") || name.contains("..")) {
            throw new FileNotFoundException("Nama berkas tidak valid");
        }
        boolean download = uri.getPathSegments().size() > 1
                && "downloads".equals(uri.getPathSegments().get(0));
        File dir = download
                ? getContext().getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)
                : new File(getContext().getCacheDir(), "updates");
        if (dir == null) throw new FileNotFoundException("Folder tidak tersedia");
        File file = new File(dir, name);
        try {
            String dirPath = dir.getCanonicalPath();
            String filePath = file.getCanonicalPath();
            if (!filePath.startsWith(dirPath + File.separator)) {
                throw new FileNotFoundException("Di luar folder update");
            }
        } catch (FileNotFoundException e) {
            throw e;
        } catch (Exception e) {
            throw new FileNotFoundException("Tidak bisa memeriksa berkas");
        }
        return file;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode)
            throws FileNotFoundException {
        if (!"r".equals(mode)) {
            throw new FileNotFoundException("Hanya baca");
        }
        return ParcelFileDescriptor.open(resolve(uri),
                ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        if (uri.getPathSegments().size() > 1
                && "downloads".equals(uri.getPathSegments().get(0))) {
            String ext = android.webkit.MimeTypeMap.getFileExtensionFromUrl(
                    uri.getLastPathSegment());
            String type = android.webkit.MimeTypeMap.getSingleton()
                    .getMimeTypeFromExtension(ext);
            return type == null ? "*/*" : type;
        }
        return "application/vnd.android.package-archive";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
            String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Hanya baca");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Hanya baca");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection,
            String[] selectionArgs) {
        throw new UnsupportedOperationException("Hanya baca");
    }
}

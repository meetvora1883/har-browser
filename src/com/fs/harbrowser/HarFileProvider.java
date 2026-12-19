package com.fs.harbrowser;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

public class HarFileProvider extends ContentProvider {
    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        File file = resolveFile(uri);
        if (file == null || !file.exists()) return null;
        String[] cols = projection != null ? projection : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor cursor = new MatrixCursor(cols, 1);
        Object[] row = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) row[i] = file.getName();
            else if (OpenableColumns.SIZE.equals(cols[i])) row[i] = file.length();
        }
        cursor.addRow(row);
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        if (uri != null) {
            String s = uri.toString().toLowerCase();
            if (s.endsWith(".apk")) return "application/vnd.android.package-archive";
            if (s.endsWith(".zip")) return "application/zip";
            if (s.endsWith(".csv")) return "text/csv";
        }
        return "application/json";
    }

    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { return 0; }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File file = resolveFile(uri);
        if (file == null || !file.exists()) {
            throw new FileNotFoundException("File not found: " + uri);
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    private File resolveFile(Uri uri) {
        if (getContext() == null || uri == null) return null;
        File ext = getContext().getExternalFilesDir(null);
        if (ext == null) return null;
        String rel = uri.getPath();
        if (rel == null) return null;
        if (rel.startsWith("/")) rel = rel.substring(1);
        if (rel.contains("..")) return null;

        File direct = new File(ext, rel);
        if (direct.exists()) return direct;

        // Legacy fallbacks
        String name = new File(rel).getName();
        File[] candidates = {
                new File(ext, "TraceWeb/recordings/har/" + name),
                new File(ext, "TraceWeb/recordings/exports/" + name),
                new File(ext, "TraceWeb/downloads/" + name),
                new File(ext, "TraceWeb/reports/" + name),
                new File(ext, "hars/" + name),
                new File(ext, "resources/" + name),
                new File(ext, "updates/" + name)
        };
        for (File c : candidates) {
            if (c.exists()) return c;
        }
        return direct;
    }
}

package org.telegram.auxwhitelistfix;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

public class SettingsProvider extends ContentProvider {
    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        Context context = getContext();
        SharedPreferences prefs = context == null
                ? null
                : context.getSharedPreferences(SettingsContract.PREF_NAME, Context.MODE_PRIVATE);
        MatrixCursor cursor = new MatrixCursor(SettingsContract.ALL_KEYS);
        Object[] row = new Object[SettingsContract.ALL_KEYS.length];
        for (int i = 0; i < SettingsContract.ALL_KEYS.length; i++) {
            boolean enabled = prefs == null || prefs.getBoolean(SettingsContract.ALL_KEYS[i], true);
            row[i] = enabled ? 1 : 0;
        }
        cursor.addRow(row);
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        return "vnd.android.cursor.row";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}

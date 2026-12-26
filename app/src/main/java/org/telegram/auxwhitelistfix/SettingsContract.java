package org.telegram.auxwhitelistfix;

import android.net.Uri;

public final class SettingsContract {
    public static final String PREF_NAME = "settings";
    public static final String AUTHORITY = "org.telegram.auxwhitelistfix.settings";
    public static final Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY + "/values");

    public static final String KEY_VIDEO_QUALITY_GUARD = "video_quality_guard";
    public static final String KEY_DOWNLOAD_POLICY_GUARD = "download_policy_guard";
    public static final String KEY_RECALL_WHITELIST_GUARD = "recall_whitelist_guard";
    public static final String KEY_REMOTE_NOTICE_BANNER_GUARD = "remote_notice_banner_guard";
    public static final String KEY_MODULE_UPDATE_BANNER_GUARD = "module_update_banner_guard";

    public static final String[] ALL_KEYS = new String[]{
            KEY_VIDEO_QUALITY_GUARD,
            KEY_DOWNLOAD_POLICY_GUARD,
            KEY_RECALL_WHITELIST_GUARD,
            KEY_REMOTE_NOTICE_BANNER_GUARD,
            KEY_MODULE_UPDATE_BANNER_GUARD
    };

    private SettingsContract() {
    }
}

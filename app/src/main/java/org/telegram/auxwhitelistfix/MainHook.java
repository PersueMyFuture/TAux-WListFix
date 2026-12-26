package org.telegram.auxwhitelistfix;

import android.app.AndroidAppHelper;
import android.content.Context;
import android.database.Cursor;
import android.os.SystemClock;
import android.util.Log;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.util.ArrayList;

public class MainHook implements IXposedHookLoadPackage {
    private static final Object UNSET = new Object();
    private static boolean loggedUpdateParams, loggedBudget, loggedResult, loggedFast, loggedPrepare, loggedBanner;
    private static boolean loggedSettingsError;
    private static volatile long lastSettingsRefresh;
    private static volatile boolean videoQualityGuard = true;
    private static volatile boolean downloadPolicyGuard = true;
    private static volatile boolean recallWhitelistGuard = true;
    private static volatile boolean remoteNoticeBannerGuard = true;
    private static volatile boolean moduleUpdateBannerGuard = true;

    private static void refreshSettings() {
        long now = SystemClock.elapsedRealtime();
        if (now - lastSettingsRefresh < 800) {
            return;
        }
        synchronized (MainHook.class) {
            now = SystemClock.elapsedRealtime();
            if (now - lastSettingsRefresh < 800) {
                return;
            }
            lastSettingsRefresh = now;
            try {
                Context context = AndroidAppHelper.currentApplication();
                if (context == null) {
                    return;
                }
                Cursor cursor = context.getContentResolver().query(
                        SettingsContract.CONTENT_URI, null, null, null, null);
                if (cursor == null) {
                    return;
                }
                try {
                    if (cursor.moveToFirst()) {
                        videoQualityGuard = readFlag(cursor, SettingsContract.KEY_VIDEO_QUALITY_GUARD);
                        downloadPolicyGuard = readFlag(cursor, SettingsContract.KEY_DOWNLOAD_POLICY_GUARD);
                        recallWhitelistGuard = readFlag(cursor, SettingsContract.KEY_RECALL_WHITELIST_GUARD);
                        remoteNoticeBannerGuard = readFlag(cursor, SettingsContract.KEY_REMOTE_NOTICE_BANNER_GUARD);
                        moduleUpdateBannerGuard = readFlag(cursor, SettingsContract.KEY_MODULE_UPDATE_BANNER_GUARD);
                    }
                } finally {
                    cursor.close();
                }
            } catch (Throwable t) {
                if (!loggedSettingsError) {
                    loggedSettingsError = true;
                    Log.e("AuxWhitelistFix", "settings query failed", t);
                }
            }
        }
    }

    private static boolean readFlag(Cursor cursor, String key) {
        int index = cursor.getColumnIndex(key);
        return index < 0 || cursor.getInt(index) != 0;
    }

    private static boolean isVideoQualityGuardEnabled() {
        refreshSettings();
        return videoQualityGuard;
    }

    private static boolean isDownloadPolicyGuardEnabled() {
        refreshSettings();
        return downloadPolicyGuard;
    }

    private static boolean isRecallWhitelistGuardEnabled() {
        refreshSettings();
        return recallWhitelistGuard;
    }

    private static boolean isRemoteNoticeBannerGuardEnabled() {
        refreshSettings();
        return remoteNoticeBannerGuard;
    }

    private static boolean isModuleUpdateBannerGuardEnabled() {
        refreshSettings();
        return moduleUpdateBannerGuard;
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        Log.e("AuxWhitelistFix", "loadPackage " + lpparam.packageName);
        // Only touch Telegram/AnMessenger processes (including renamed applicationIds).
        try {
            XposedHelpers.findClass("org.telegram.messenger.ApplicationLoader", lpparam.classLoader);
        } catch (Throwable t) {
            return;
        }

        // 1) Keep the original TAuxiliary hardcoded whitelist fix (module classes may
        //    not be visible from the target classloader, so this is best-effort).
        try {
            final String clsName = "\u02be\u02ce";
            final String methodName = "\u02bc";
            Class<?> c = XposedHelpers.findClass(clsName, lpparam.classLoader);
            XposedHelpers.findAndHookMethod(c, methodName, long.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (isRecallWhitelistGuardEnabled()) {
                        param.setResult(Boolean.FALSE);
                    }
                }
            });
            Log.e("AuxWhitelistFix", "hooked " + clsName + "." + methodName);
        } catch (Throwable t) {
            Log.e("AuxWhitelistFix", "whitelist hook skipped: " + t);
        }

        // 2) Best-effort: stop TAuxiliary's VideoPlayer quality picker hook (k8)
        //    from choosing a quality for single-quality / empty-quality streams.
        try {
            final String k8 = "k8";
            final String k8register = "\u02c6";
            Class<?> c = XposedHelpers.findClass(k8, lpparam.classLoader);
            XposedHelpers.findAndHookMethod(c, k8register, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (isVideoQualityGuardEnabled()) {
                        param.setResult(null);
                    }
                }
            });
            Log.e("AuxWhitelistFix", "blocked " + k8 + "." + k8register);
        } catch (Throwable t) {
            Log.e("AuxWhitelistFix", "k8 register hook skipped: " + t);
        }

        try {
            final String vi = "vi";
            final String pick = "\u02be";
            Class<?> c = XposedHelpers.findClass(vi, lpparam.classLoader);
            XposedHelpers.findAndHookMethod(c, pick, ArrayList.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (isVideoQualityGuardEnabled()) {
                        param.setResult(null);
                    }
                }
            });
            Log.e("AuxWhitelistFix", "neutralized " + vi + "." + pick);
        } catch (Throwable t) {
            Log.e("AuxWhitelistFix", "vi hook skipped: " + t);
        }

        // 3) Reliable target-side guard: TAuxiliary's k8 before-hook replaces a null
        //    VideoPlayer.preparePlayer(ArrayList, Quality) quality with one selected
        //    from the list (even when list has only one quality). That forces explicit
        //    quality/HLS selection and causes stuttering for videos without quality
        //    options. Capture the original argument before TAuxiliary's hook and
        //    restore it after TAuxiliary's hook (priority 100 -> 50 -> 0).
        try {
            final Class<?> qualityClass = XposedHelpers.findClass(
                    "org.telegram.ui.Components.VideoPlayer$Quality", lpparam.classLoader);
            final ThreadLocal<Object> originalQuality = new ThreadLocal<Object>() {
                @Override
                protected Object initialValue() {
                    return UNSET;
                }
            };
            XposedHelpers.findAndHookMethod(
                    "org.telegram.ui.Components.VideoPlayer",
                    lpparam.classLoader,
                    "preparePlayer",
                    ArrayList.class,
                    qualityClass,
                    new XC_MethodHook(100) {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (!isVideoQualityGuardEnabled()) {
                                originalQuality.set(UNSET);
                                return;
                            }
                            originalQuality.set(param.args[1]);
                        }
                    });
            XposedHelpers.findAndHookMethod(
                    "org.telegram.ui.Components.VideoPlayer",
                    lpparam.classLoader,
                    "preparePlayer",
                    ArrayList.class,
                    qualityClass,
                    new XC_MethodHook(0) {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            Object original = originalQuality.get();
                            if (original != UNSET) {
                                param.args[1] = original;
                                if (!loggedPrepare) {
                                    loggedPrepare = true;
                                    Log.e("AuxWhitelistFix", "preparePlayer quality restored");
                                }
                            }
                        }

                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            originalQuality.set(UNSET);
                        }
                    });
            Log.e("AuxWhitelistFix", "installed VideoPlayer.preparePlayer guard");
        } catch (Throwable t) {
            Log.e("AuxWhitelistFix", "VideoPlayer guard skipped: " + t);
        }

        // 4) Restore Telegram's original FileLoadOperation download policy.
        //    TAuxiliary's C1637/C1640 before-hooks run at priority 50 and call
        //    param.setResult(...), which stops lower-priority before-hooks from running.
        //    A priority-100 AFTER-hook always runs after TAuxiliary's early return, so
        //    re-invoke the original method there.
        try {
            final Class<?> requestInfoClass = XposedHelpers.findClass(
                    "org.telegram.messenger.FileLoadOperation$RequestInfo", lpparam.classLoader);
            final Class<?> tlErrorClass = XposedHelpers.findClass(
                    "org.telegram.tgnet.TLRPC$TL_error", lpparam.classLoader);
            XposedHelpers.findAndHookMethod(
                    "org.telegram.messenger.FileLoadOperation",
                    lpparam.classLoader,
                    "updateParams",
                    new XC_MethodHook(100) {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            if (!isDownloadPolicyGuardEnabled()) {
                                return;
                            }
                            try {
                                Object result = XposedBridge.invokeOriginalMethod(
                                        param.method, param.thisObject, param.args);
                                param.setResult(result);
                                if (!loggedUpdateParams) {
                                    loggedUpdateParams = true;
                                    Log.e("AuxWhitelistFix", "updateParams restored");
                                }
                            } catch (Throwable t) {
                                Log.e("AuxWhitelistFix", "restore updateParams failed", t);
                            }
                        }
                    });
            XposedHelpers.findAndHookMethod(
                    "org.telegram.messenger.FileLoadOperation",
                    lpparam.classLoader,
                    "updateDownloadByteBudget",
                    new XC_MethodHook(100) {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            if (!isDownloadPolicyGuardEnabled()) {
                                return;
                            }
                            try {
                                Object result = XposedBridge.invokeOriginalMethod(
                                        param.method, param.thisObject, param.args);
                                param.setResult(result);
                                if (!loggedBudget) {
                                    loggedBudget = true;
                                    Log.e("AuxWhitelistFix", "updateDownloadByteBudget restored");
                                }
                            } catch (Throwable t) {
                                Log.e("AuxWhitelistFix", "restore updateDownloadByteBudget failed", t);
                            }
                        }
                    });
            XposedHelpers.findAndHookMethod(
                    "org.telegram.messenger.FileLoadOperation",
                    lpparam.classLoader,
                    "processRequestResult",
                    requestInfoClass,
                    tlErrorClass,
                    new XC_MethodHook(100) {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            if (!isDownloadPolicyGuardEnabled()) {
                                return;
                            }
                            try {
                                Object error = param.args.length > 1 ? param.args[1] : null;
                                Object requestInfo = param.args.length > 0 ? param.args[0] : null;
                                if (error == null || requestInfo == null) {
                                    return;
                                }
                                String text = (String) XposedHelpers.getObjectField(error, "text");
                                boolean forceSmall = XposedHelpers.getBooleanField(
                                        requestInfo, "forceSmallChunk");
                                // Exactly the condition under which TAuxiliary's C1641
                                // before-hook replaces the result with Boolean.FALSE.
                                if (Boolean.FALSE.equals(param.getResult())
                                        && text != null && text.contains("LIMIT_INVALID")
                                        && !forceSmall) {
                                    Object result = XposedBridge.invokeOriginalMethod(
                                            param.method, param.thisObject, param.args);
                                    param.setResult(result);
                                    Log.e("AuxWhitelistFix", "restored LIMIT_INVALID handling");
                                }
                            } catch (Throwable t) {
                                Log.e("AuxWhitelistFix", "restore processRequestResult failed", t);
                            }
                        }
                    });
            Log.e("AuxWhitelistFix", "installed FileLoadOperation after-hooks");
        } catch (Throwable t) {
            Log.e("AuxWhitelistFix", "FileLoadOperation guard skipped", t);
        }

        // 5) Restore DownloadSpeedEstimator.isFast() (TAuxiliary C1640 before-hook
        //    always returns Boolean.TRUE at priority 50).
        try {
            XposedHelpers.findAndHookMethod(
                    "org.telegram.messenger.DownloadSpeedEstimator",
                    lpparam.classLoader,
                    "isFast",
                    new XC_MethodHook(100) {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            if (!isDownloadPolicyGuardEnabled()) {
                                return;
                            }
                            try {
                                Object result = XposedBridge.invokeOriginalMethod(
                                        param.method, param.thisObject, param.args);
                                param.setResult(result);
                                if (!loggedFast) {
                                    loggedFast = true;
                                    Log.e("AuxWhitelistFix", "isFast restored");
                                }
                            } catch (Throwable t) {
                                Log.e("AuxWhitelistFix", "restore isFast failed", t);
                            }
                        }
                    });
            Log.e("AuxWhitelistFix", "installed DownloadSpeedEstimator after-hook");
        } catch (Throwable t) {
            Log.e("AuxWhitelistFix", "DownloadSpeedEstimator guard skipped", t);
        }

        // 6) Remove TAuxiliary's remotely pushed DialogsActivity banner cells
        //    (noticeHintCell / updateModuleHintCell). TAuxiliary injects them in its
        //    updateDialogsHint before-hook; strip them after the original method.
        try {
            XposedHelpers.findAndHookMethod(
                    "org.telegram.ui.DialogsActivity",
                    lpparam.classLoader,
                    "updateDialogsHint",
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            removeTaunxBanners(param.thisObject);
                        }
                    });
            Log.e("AuxWhitelistFix", "installed DialogsActivity.updateDialogsHint banner guard");
        } catch (Throwable t) {
            Log.e("AuxWhitelistFix", "DialogsActivity banner guard skipped", t);
        }
    }

    private static void removeTaunxBanners(Object fragment) {
        try {
            Object layout = XposedHelpers.getObjectField(fragment, "topPanelLayout");
            if (!(layout instanceof android.view.ViewGroup)) {
                return;
            }
            android.view.ViewGroup group = (android.view.ViewGroup) layout;
            refreshSettings();
            boolean removeNotice = remoteNoticeBannerGuard;
            boolean removeModuleUpdate = moduleUpdateBannerGuard;
            if (!removeNotice && !removeModuleUpdate) {
                return;
            }
            String[] tags = new String[]{"noticeHintCell", "updateModuleHintCell"};
            for (String tag : tags) {
                if ("noticeHintCell".equals(tag) && !removeNotice) {
                    continue;
                }
                if ("updateModuleHintCell".equals(tag) && !removeModuleUpdate) {
                    continue;
                }
                android.view.View v = group.findViewWithTag(tag);
                while (v != null) {
                    group.removeView(v);
                    if (!loggedBanner) {
                        loggedBanner = true;
                        Log.e("AuxWhitelistFix", "removed TAux banner: " + tag);
                    }
                    v = group.findViewWithTag(tag);
                }
            }
        } catch (Throwable t) {
            Log.e("AuxWhitelistFix", "remove TAux banners failed", t);
        }
    }
}

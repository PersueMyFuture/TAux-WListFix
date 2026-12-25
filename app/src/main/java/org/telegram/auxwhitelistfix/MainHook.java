package org.telegram.auxwhitelistfix;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.util.ArrayList;

public class MainHook implements IXposedHookLoadPackage {
    private static final Object UNSET = new Object();

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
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
                    param.setResult(Boolean.FALSE);
                }
            });
            XposedBridge.log("AuxWhitelistFix: hooked " + clsName + "." + methodName);
        } catch (Throwable t) {
            XposedBridge.log("AuxWhitelistFix: whitelist hook skipped: " + t);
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
                    param.setResult(null);
                }
            });
            XposedBridge.log("AuxWhitelistFix: blocked " + k8 + "." + k8register);
        } catch (Throwable t) {
            XposedBridge.log("AuxWhitelistFix: k8 register hook skipped: " + t);
        }

        try {
            final String vi = "vi";
            final String pick = "\u02be";
            Class<?> c = XposedHelpers.findClass(vi, lpparam.classLoader);
            XposedHelpers.findAndHookMethod(c, pick, ArrayList.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    param.setResult(null);
                }
            });
            XposedBridge.log("AuxWhitelistFix: neutralized " + vi + "." + pick);
        } catch (Throwable t) {
            XposedBridge.log("AuxWhitelistFix: vi hook skipped: " + t);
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
                            }
                        }

                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            originalQuality.set(UNSET);
                        }
                    });
            XposedBridge.log("AuxWhitelistFix: installed VideoPlayer.preparePlayer guard");
        } catch (Throwable t) {
            XposedBridge.log("AuxWhitelistFix: VideoPlayer guard skipped: " + t);
        }

        // 4) Restore Telegram's original FileLoadOperation download policy.
        //    TAuxiliary's C1637 before-hook replaces updateParams()/updateDownloadByteBudget()
        //    with fixed values, and C1640 forces DownloadSpeedEstimator.isFast to true and blocks
        //    LIMIT_INVALID handling in processRequestResult(). Our priority-0 hooks run after
        //    TAuxiliary's default priority-50 hooks and invoke the original methods again.
        try {
            final Class<?> requestInfoClass = XposedHelpers.findClass(
                    "org.telegram.messenger.FileLoadOperation$RequestInfo", lpparam.classLoader);
            final Class<?> tlErrorClass = XposedHelpers.findClass(
                    "org.telegram.tgnet.TLRPC$TL_error", lpparam.classLoader);
            XposedHelpers.findAndHookMethod(
                    "org.telegram.messenger.FileLoadOperation",
                    lpparam.classLoader,
                    "updateParams",
                    new XC_MethodHook(0) {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                XposedBridge.invokeOriginalMethod(param.method, param.thisObject, param.args);
                            } catch (Throwable t) {
                                XposedBridge.log("AuxWhitelistFix: restore updateParams failed: " + t);
                            }
                        }
                    });
            XposedHelpers.findAndHookMethod(
                    "org.telegram.messenger.FileLoadOperation",
                    lpparam.classLoader,
                    "updateDownloadByteBudget",
                    new XC_MethodHook(0) {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                XposedBridge.invokeOriginalMethod(param.method, param.thisObject, param.args);
                            } catch (Throwable t) {
                                XposedBridge.log("AuxWhitelistFix: restore updateDownloadByteBudget failed: " + t);
                            }
                        }
                    });
            XposedHelpers.findAndHookMethod(
                    "org.telegram.messenger.FileLoadOperation",
                    lpparam.classLoader,
                    "processRequestResult",
                    requestInfoClass,
                    tlErrorClass,
                    new XC_MethodHook(0) {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            // TAuxiliary only sets a non-null Boolean.FALSE result when it blocks
                            // LIMIT_INVALID handling; in that case rerun the original method.
                            if (param.getResult() == null && !param.hasThrowable()) {
                                return;
                            }
                            try {
                                Object result = XposedBridge.invokeOriginalMethod(
                                        param.method, param.thisObject, param.args);
                                param.setResult(result);
                            } catch (Throwable t) {
                                XposedBridge.log("AuxWhitelistFix: restore processRequestResult failed: " + t);
                            }
                        }
                    });
            XposedBridge.log("AuxWhitelistFix: restored FileLoadOperation download policy");
        } catch (Throwable t) {
            XposedBridge.log("AuxWhitelistFix: FileLoadOperation guard skipped: " + t);
        }

        // 5) Restore DownloadSpeedEstimator.isFast() (TAuxiliary C1640 forces it to true).
        try {
            XposedHelpers.findAndHookMethod(
                    "org.telegram.messenger.DownloadSpeedEstimator",
                    lpparam.classLoader,
                    "isFast",
                    new XC_MethodHook(0) {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (param.getResult() == null && !param.hasThrowable()) {
                                return;
                            }
                            try {
                                Object result = XposedBridge.invokeOriginalMethod(
                                        param.method, param.thisObject, param.args);
                                param.setResult(result);
                            } catch (Throwable t) {
                                XposedBridge.log("AuxWhitelistFix: restore isFast failed: " + t);
                            }
                        }
                    });
            XposedBridge.log("AuxWhitelistFix: restored DownloadSpeedEstimator.isFast");
        } catch (Throwable t) {
            XposedBridge.log("AuxWhitelistFix: DownloadSpeedEstimator guard skipped: " + t);
        }
    }
}

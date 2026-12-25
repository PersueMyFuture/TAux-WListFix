package org.telegram.auxwhitelistfix;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.util.ArrayList;

public class MainHook implements IXposedHookLoadPackage {
    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        // Only touch Telegram/AnMessenger processes (including renamed applicationIds).
        try {
            XposedHelpers.findClass("org.telegram.messenger.ApplicationLoader", lpparam.classLoader);
        } catch (Throwable t) {
            return;
        }

        // 1) Keep the original TAuxiliary hardcoded whitelist fix.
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

        // 2) Stop TAuxiliary's VideoPlayer quality picker hook (k8) from running.
        //    k8 registers itself via k8.ˆ(); instead of relying on hook order, also
        //    neutralize vi.ʾ(ArrayList) which k8 calls while choosing a quality.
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
                    // TAux's k8 calls this when select==null; returning null leaves
                    // Telegram's preparePlayer(qualities, null) behavior untouched
                    // and avoids its IndexOutOfBoundsException on empty lists.
                    param.setResult(null);
                }
            });
            XposedBridge.log("AuxWhitelistFix: neutralized " + vi + "." + pick);
        } catch (Throwable t) {
            XposedBridge.log("AuxWhitelistFix: vi hook skipped: " + t);
        }
    }
}

package org.telegram.auxwhitelistfix;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class MainHook implements IXposedHookLoadPackage {
    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (!lpparam.packageName.contains("telegram")) return;
        final String clsName = "\u02be\u02ce";
        final String methodName = "\u02bc";
        try {
            Class<?> c = XposedHelpers.findClass(clsName, lpparam.classLoader);
            XposedHelpers.findAndHookMethod(c, methodName, long.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    param.setResult(Boolean.FALSE);
                }
            });
            XposedBridge.log("AuxWhitelistFix: hooked " + clsName + "." + methodName);
        } catch (Throwable t) {
            XposedBridge.log("AuxWhitelistFix: " + t);
        }
    }
}

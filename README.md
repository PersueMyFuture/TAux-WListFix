# TAux-WListFix

LSPosed / Xposed module that neutralizes the hardcoded anti-recall whitelist in **TAuxiliary** (Telegram auxiliary module).

## What it does

TAuxiliary embeds a hardcoded list of 8 chat IDs in `Lʾˎ;` (`<clinit>` builds a `CopyOnWriteArraySet<Long>`), and exposes `ʼ(J)Z` which checks membership in that set. Those chats are treated as whitelisted and recall-blocking does not apply to them, and they cannot be removed from the app's settings UI.

This module hooks `Lʾˎ;->ʼ(J)Z` and always forces the result to `false`, so the hardcoded whitelist no longer applies. The user-configurable list in `user_settings.xml` (`blockRecallMessageExcludeChats`) is not touched.

Scope check: only processes whose package name contains `telegram` are hooked.

## Install

1. Install the APK (`org.telegram.auxwhitelistfix`).
2. LSPosed Manager -> Modules -> enable **TAux Whitelist Fix**.
3. Set its scope to the Telegram package (e.g. `org.telegram.messenger.web`).
4. Restart Telegram.

## Build

Requires Android SDK build-tools (d8/aapt2/zipalign/apksigner), JDK 11+, and the Xposed API 82 jar (`de.robv.android.xposed:api:82`).

```bash
./build.sh        # produces aux-whitelist-fix.apk
```

The script uses `$ANDROID_HOME`, `$XPOSED_API` and `$KEYSTORE` (defaults: `~/Android/Sdk`, gradle cache path, `~/.android/debug.keystore`).

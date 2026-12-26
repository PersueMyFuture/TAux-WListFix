# TAux-WListFix

LSPosed / Xposed module that neutralizes TAuxiliary's hardcoded anti-recall whitelist and its broken video-quality hook.

## What it does

1. TAuxiliary embeds a hardcoded list of 8 chat IDs in `Lʾˎ;` and exposes `ʼ(J)Z` which checks membership in that set. This module hooks that method and always forces the result to `false`, so the hardcoded whitelist no longer applies. The user-configurable list in `user_settings.xml` (`blockRecallMessageExcludeChats`) is not touched.
2. TAuxiliary's `k8` feature (`SetDefaultVideoPlaybackQuality`) hooks `VideoPlayer.preparePlayer(ArrayList, Quality)`. When `select` is `null`, it calls `vi.ʾ(ArrayList)` to pick a quality; an empty quality list makes that helper throw `IndexOutOfBoundsException`, which breaks/stutters video previews (for example in the download list). This module blocks `k8.ˆ()` from registering and also neutralizes `vi.ʾ(ArrayList)` by returning `null` (best-effort). Since TAuxiliary's own classes live in its module classloader, it additionally hooks the target `VideoPlayer.preparePlayer(ArrayList, Quality)` directly: a high-priority hook captures Telegram's original `select` argument before TAuxiliary's hook runs, and a low-priority hook restores it afterwards. This prevents TAuxiliary from forcing an explicit quality (breaking auto/HLS selection) even for videos with only one quality option.

The module no longer restricts itself to package names containing `telegram`, so it also applies to renamed builds such as `An.Messenger` and `org.telegram.messenger.debug`.

3. TAuxiliary's `C1637` hook replaces `FileLoadOperation.updateParams()` and `updateDownloadByteBudget()` with fixed 128KB/4-request values, and `C1640` forces `DownloadSpeedEstimator.isFast()` to true and blocks `LIMIT_INVALID` handling in `FileLoadOperation.processRequestResult()`. This stalls video when seeking into an unbuffered region. The module hooks those target methods with priority-100 **after** hooks (TAuxiliary's priority-50 before-hooks call `setResult` and skip lower-priority hooks; after-hooks still run) and re-invokes the original methods so Telegram's normal adaptive download policy and server-limit retry logic apply.

4. TAuxiliary injects remotely pushed announcement banners (`noticeHintCell`) and its module-update banner (`updateModuleHintCell`) into `DialogsActivity.topPanelLayout` from its `updateDialogsHint` before-hook. The module hooks `DialogsActivity.updateDialogsHint()` with an after-hook and removes any `DialogsHintCell` carrying those two tags, so TAuxiliary's hot-pushed lottery/announcement banners do not appear. Native Telegram hint cells (including gift-auction hints) are left untouched.

## Settings

The module now ships a launcher activity **TAux Whitelist Fix** with five independent switches (all default on, applied within ~1 second, no Telegram restart needed):

1. **媒体播放器画质保护** — `VideoPlayer.preparePlayer(ArrayList, Quality)` quality guard.
2. **下载策略保护** — `FileLoadOperation.updateParams/updateDownloadByteBudget/processRequestResult` and `DownloadSpeedEstimator.isFast` restore hooks.
3. **内置防撤回白名单** — TAuxiliary hardcoded anti-recall whitelist bypass (best-effort; depends on TAuxiliary's classloader).
4. **远程公告横幅** — removes TAuxiliary's hot-pushed `noticeHintCell` banner.
5. **模块更新横幅** — removes TAuxiliary's `updateModuleHintCell` banner.

The switches are stored in the module's `settings` SharedPreferences and exposed read-only to hooked apps through the exported `SettingsProvider` at `content://org.telegram.auxwhitelistfix.settings/values`.

## Install

1. Install the APK (`org.telegram.auxwhitelistfix`).
2. LSPosed Manager -> Modules -> enable **TAux Whitelist Fix**.
3. Set its scope to the Telegram package (for example `An.Messenger`, `org.telegram.messenger.web`, or `org.telegram.messenger.debug`).
4. Restart Telegram.

## Build

Requires Android SDK build-tools 35.0.0 (d8/aapt2/zipalign/apksigner; build-tools 34's d8 crashes on JDK 21 inner classes), JDK 11+, and the Xposed API 82 jar (`de.robv.android.xposed:api:82`). `build.sh` compiles all inner classes into `classes.dex`.

```bash
./build.sh        # produces aux-whitelist-fix.apk
```

The script uses `$ANDROID_HOME`, `$XPOSED_API` and `$KEYSTORE` (defaults: `~/Android/Sdk`, gradle cache path, `~/.android/debug.keystore`).

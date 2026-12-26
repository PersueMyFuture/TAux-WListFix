package org.telegram.auxwhitelistfix;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

public class SettingsActivity extends Activity {
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(SettingsContract.PREF_NAME, MODE_PRIVATE);

        final ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFFF4F4F4);
        scroll.setFillViewport(true);

        final LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(24));
        scroll.addView(root, new ScrollView.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        scroll.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top;
                int bottom;
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets bars =
                            insets.getInsets(WindowInsets.Type.systemBars());
                    top = bars.top;
                    bottom = bars.bottom;
                } else {
                    top = insets.getSystemWindowInsetTop();
                    bottom = insets.getSystemWindowInsetBottom();
                }
                v.setPadding(0, top, 0, bottom);
                return insets;
            }
        });

        TextView title = new TextView(this);
        title.setText("TAux Whitelist Fix");
        title.setTextSize(22f);
        title.setTextColor(0xFF212121);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("TAux 修正功能开关 · 修改后实时生效（下次触发对应功能时应用），无需重启 Telegram");
        subtitle.setTextSize(13f);
        subtitle.setTextColor(0xFF777777);
        subtitle.setPadding(0, dp(4), 0, dp(16));
        root.addView(subtitle);

        addToggle(root, "媒体播放器画质保护",
                "恢复 VideoPlayer.preparePlayer 的原始画质选择，阻止 TAux 强制选择画质导致视频卡顿。",
                SettingsContract.KEY_VIDEO_QUALITY_GUARD);
        addToggle(root, "下载策略保护",
                "恢复 Telegram 原始下载分块、并发数、测速判断和 LIMIT_INVALID 重试逻辑。",
                SettingsContract.KEY_DOWNLOAD_POLICY_GUARD);
        addToggle(root, "内置防撤回白名单",
                "禁用 TAux 硬编码的防撤回白名单（尽力而为，受 TAux 模块类加载器限制）。",
                SettingsContract.KEY_RECALL_WHITELIST_GUARD);
        addToggle(root, "远程公告横幅",
                "移除 TAux 热推送的公告/抽奖横幅（noticeHintCell）。",
                SettingsContract.KEY_REMOTE_NOTICE_BANNER_GUARD);
        addToggle(root, "模块更新横幅",
                "移除 TAux 的模块更新提示横幅（updateModuleHintCell）。",
                SettingsContract.KEY_MODULE_UPDATE_BANNER_GUARD);

        setContentView(scroll);
    }

    private void addToggle(LinearLayout root, String titleText, String summaryText,
                           final String key) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(makeRowBackground());
        row.setPadding(dp(16), dp(12), dp(10), dp(12));

        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.bottomMargin = dp(12);
        row.setLayoutParams(rowParams);

        LinearLayout textColumn = new LinearLayout(this);
        textColumn.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextSize(16f);
        title.setTextColor(0xFF212121);
        title.setTypeface(Typeface.DEFAULT_BOLD);

        TextView summary = new TextView(this);
        summary.setText(summaryText);
        summary.setTextSize(13f);
        summary.setTextColor(0xFF777777);
        summary.setPadding(0, dp(3), dp(8), 0);

        textColumn.addView(title);
        textColumn.addView(summary);
        row.addView(textColumn, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        final Switch toggle = new Switch(this);
        toggle.setChecked(prefs.getBoolean(key, true));
        toggle.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                prefs.edit().putBoolean(key, isChecked).apply();
            }
        });
        row.addView(toggle);

        root.addView(row);
    }

    private GradientDrawable makeRowBackground() {
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.WHITE);
        background.setCornerRadius(dp(14));
        return background;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}

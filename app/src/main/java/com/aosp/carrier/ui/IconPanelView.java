package com.aosp.carrier.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.reflect.Constructor;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 「图标管理」独立页：在设置进程里用一个全屏覆盖层铺在「显示」页上方，
 * 顶部是返回箭头 + 标题，中间是分组开关列表，底部是「重启系统界面」。
 *
 * 之前用 androidx Fragment 做子页，在 PixelOS 14 上要么旧页残留、要么
 * hide/add 方法解析不到；改成纯 View 覆盖，只依赖 Activity 和 View，
 * 不管设备上的 fragment 库是什么版本都能跑起来。
 */
public final class IconPanelView {

    private static final String TAG = "carrier_icon_panel";
    private static final String KEY = "pe_l10n_hide_icons";

    /** 槽位名, 显示名 */
    private static final String[] ITEMS = {
            "mobile", "移动信号",
            "mobile_roaming", "漫游 R",
            "wifi", "WiFi 信号",
            "airplane", "飞行模式",
            "ethernet", "有线网络",
            "battery", "电池图标",
            "alarm_clock", "闹钟",
            "bluetooth", "蓝牙",
            "location", "定位",
            "headset", "耳机",
            "nfc", "NFC",
            "vpn", "VPN 钥匙",
            "cast", "投屏",
            "zen", "勿扰",
            "hotspot", "热点",
            "volume", "静音/振动",
            "screen_record", "屏幕录制",
            "ime", "输入法",
            "managed_profile", "工作资料",
    };

    /** 分组：从某某下标开始插入一条分组标题 */
    private static final String[] GROUPS = {
            "0", "信号与网络",
            "10", "状态图标",
            "24", "系统提示",
    };

    private IconPanelView() {
    }

    public static void show(Activity activity) {
        if (activity == null) {
            return;
        }
        try {
            ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
            View old = decor.findViewWithTag(TAG);
            if (old != null) {
                decor.removeView(old);
            }
            final View overlay = build(activity, decor);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            lp.topMargin = statusBarHeight(activity);
            overlay.setLayoutParams(lp);
            decor.addView(overlay);
        } catch (Throwable t) {
            android.util.Log.w("CarrierOpt", "icon panel view fail", t);
        }
    }

    private static View build(final Context ctx, final ViewGroup decor) {
        int bg = themeColor(ctx, android.R.attr.colorBackground, 0xFFF3F4F6);
        int primary = themeColor(ctx, android.R.attr.textColorPrimary, 0xFF1A1C1E);
        int secondary = themeColor(ctx, android.R.attr.textColorSecondary, 0xFF8A8F98);
        int divider = 0x26808080;

        FrameLayout overlay = new FrameLayout(ctx);
        overlay.setTag(TAG);
        overlay.setClickable(true);
        overlay.setBackgroundColor(bg);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);

        // ---- 顶部：返回 + 标题 ----
        FrameLayout bar = new FrameLayout(ctx);
        TextView back = new TextView(ctx);
        back.setText("\u2190");
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        back.setTextColor(primary);
        back.setGravity(Gravity.CENTER);
        back.setPadding(dp(ctx, 16), 0, dp(ctx, 16), 0);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                decor.removeView(overlay);
            }
        });
        FrameLayout.LayoutParams backLp = new FrameLayout.LayoutParams(
                dp(ctx, 56), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START);
        bar.addView(back, backLp);

        TextView title = new TextView(ctx);
        title.setText("图标管理");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(primary);
        title.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams titleLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER);
        titleLp.leftMargin = dp(ctx, 56);
        titleLp.rightMargin = dp(ctx, 56);
        bar.addView(title, titleLp);

        root.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 56)));
        root.addView(line(ctx, divider));

        // ---- 中间：开关列表 ----
        ScrollView scroller = new ScrollView(ctx);
        scroller.setFillViewport(true);
        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);

        TextView hint = new TextView(ctx);
        hint.setText("勾选后该图标不再显示，改完点下面的按钮统一生效。");
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hint.setTextColor(secondary);
        hint.setPadding(dp(ctx, 20), dp(ctx, 14), dp(ctx, 20), dp(ctx, 6));
        list.addView(hint);

        Set<String> hidden = hidden(ctx);
        int g = 0;
        for (int i = 0; i < ITEMS.length; i += 2) {
            if (g < GROUPS.length && Integer.parseInt(GROUPS[g]) == i) {
                list.addView(groupTitle(ctx, GROUPS[g + 1], primary));
                g += 2;
            }
            list.addView(row(ctx, ITEMS[i], ITEMS[i + 1], hidden.contains(ITEMS[i]),
                    primary, divider));
            list.addView(line(ctx, divider));
        }

        scroller.setPadding(0, 0, 0, dp(ctx, 88));
        scroller.setClipToPadding(false);
        scroller.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroller, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // ---- 底部：重启系统界面（固定在覆盖层底部，不随列表滚动） ----
        TextView restart = new TextView(ctx);
        restart.setText("重启系统界面");
        restart.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        restart.setTypeface(Typeface.DEFAULT_BOLD);
        restart.setTextColor(primary);
        restart.setGravity(Gravity.CENTER);
        GradientDrawable bgr = new GradientDrawable();
        bgr.setColor(0x22808080);
        bgr.setCornerRadius(dp(ctx, 12));
        restart.setBackground(bgr);
        restart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent i = new Intent("com.aosp.carrier.RESTART");
                    i.setPackage("com.android.systemui");
                    ctx.sendBroadcast(i);
                    Toast.makeText(ctx, "正在重启系统界面", Toast.LENGTH_SHORT).show();
                } catch (Throwable t) {
                    Toast.makeText(ctx, "重启失败", Toast.LENGTH_SHORT).show();
                }
            }
        });
        FrameLayout.LayoutParams restartLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 50),
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        restartLp.setMargins(dp(ctx, 20), 0, dp(ctx, 20), dp(ctx, 16));
        overlay.addView(restart, restartLp);

        overlay.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        return overlay;
    }

    private static View row(final Context ctx, final String slot, String label,
                            boolean checked, int primary, int divider) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(ctx, 20), 0, dp(ctx, 16), 0);
        row.setBackgroundColor(0x00000000);

        TextView t = new TextView(ctx);
        t.setText(label);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setTextColor(primary);
        row.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final ToggleView sw = new ToggleView(ctx);
        sw.setChecked(checked);
        sw.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean now = !sw.isChecked();
                sw.setChecked(now);
                onToggle(ctx, slot, now);
            }
        });
        row.addView(sw, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setMinimumHeight(dp(ctx, 56));
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 56)));
        return row;
    }

    private static View groupTitle(Context ctx, String text, int color) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTextColor(color);
        tv.setAlpha(0.7f);
        tv.setPadding(dp(ctx, 20), dp(ctx, 18), dp(ctx, 20), dp(ctx, 4));
        return tv;
    }

    private static View line(Context ctx, int color) {
        View v = new View(ctx);
        v.setBackgroundColor(color);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1));
        return v;
    }

    // ---------------- 配置读写 ----------------

    private static Set<String> hidden(Context ctx) {
        Set<String> set = new LinkedHashSet<String>();
        try {
            String v = Settings.System.getString(ctx.getContentResolver(), KEY);
            if (v != null) {
                for (String s : v.split(",")) {
                    String t = s.trim();
                    if (!t.isEmpty()) {
                        set.add(t);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return set;
    }

    private static void onToggle(Context ctx, String slot, boolean hide) {
        try {
            Set<String> set = hidden(ctx);
            if (hide) {
                set.add(slot);
            } else {
                set.remove(slot);
            }
            StringBuilder sb = new StringBuilder();
            for (String s : set) {
                if (sb.length() > 0) {
                    sb.append(',');
                }
                sb.append(s);
            }
            Settings.System.putString(ctx.getContentResolver(), KEY, sb.toString());
        } catch (Throwable t) {
            android.util.Log.w("CarrierOpt", "icon save fail", t);
        }
    }

    // ---------------- 尺寸与主题 ----------------

    private static int dp(Context ctx, int v) {
        return (int) (v * ctx.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static int statusBarHeight(Context ctx) {
        try {
            int id = ctx.getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (id != 0) {
                return ctx.getResources().getDimensionPixelSize(id);
            }
        } catch (Throwable ignored) {
        }
        return dp(ctx, 24);
    }

    private static int themeColor(Context ctx, int attr, int def) {
        try {
            TypedValue tv = new TypedValue();
            if (ctx.getTheme().resolveAttribute(attr, tv, true)) {
                if (tv.type >= TypedValue.TYPE_FIRST_COLOR_INT
                        && tv.type <= TypedValue.TYPE_LAST_COLOR_INT) {
                    return tv.data;
                }
                if (tv.resourceId != 0) {
                    return ctx.getResources().getColor(tv.resourceId, ctx.getTheme());
                }
            }
        } catch (Throwable ignored) {
        }
        return def;
    }
}

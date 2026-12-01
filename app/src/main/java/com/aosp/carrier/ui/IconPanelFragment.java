package com.aosp.carrier.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;

import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;

import com.aosp.carrier.Sys;

/**
 * 图标管理子页：从「设置 - 显示」的运营商面板点进来，替换掉当前页面内容，
 * 一路是开关，最后一行统一重启系统界面。这里只写配置，不直接操作 SystemUI。
 *
 * 这个类不打包在模块 APK 里被 Settings 自己加载，而是由 SettingsPanelHook 用
 * Settings 进程的 ClassLoader 当父加载器临时加载，所以 androidx.preference 用的是
 * 系统设置自带的那一份（compileOnly，不进包）。
 */
public class IconPanelFragment extends PreferenceFragmentCompat {

    private static final String KEY = "hide_icons";

    /** 槽位名, 显示名 */
    private static final String[] ITEMS = {
            "mobile", "移动信号",
            "mobile_roaming", "漫游 R",
            "wifi", "WiFi 信号",
            "battery", "电池图标",
            "airplane", "飞行模式",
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
            "ethernet", "有线网络",
            "ime", "输入法",
            "managed_profile", "工作资料",
    };

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context ctx = getContext();
        if (ctx == null) {
            ctx = getActivity();
        }
        final Context c = ctx;
        try {
            getActivity().setTitle("图标管理");
        } catch (Throwable ignored) {
        }
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(c);
        setPreferenceScreen(screen);

        java.util.Set<String> hidden = hidden(c);
        for (int i = 0; i < ITEMS.length; i += 2) {
            final String slot = ITEMS[i];
            SwitchPreferenceCompat sw = new SwitchPreferenceCompat(c);
            sw.setTitle(ITEMS[i + 1]);
            sw.setKey("icon_" + slot);
            sw.setPersistent(false);
            sw.setChecked(hidden.contains(slot));
            sw.setOrder(i);
            sw.setOnPreferenceChangeListener(new Preference.OnPreferenceChangeListener() {
                @Override
                public boolean onPreferenceChange(Preference preference, Object newValue) {
                    onToggle(c, slot, Boolean.TRUE.equals(newValue));
                    return true;
                }
            });
            screen.addPreference(sw);
        }

        Preference restart = new Preference(c);
        restart.setTitle("重启系统界面");
        restart.setSummary("应用上面的开关");
        restart.setOrder(10000);
        restart.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
            @Override
            public boolean onPreferenceClick(Preference preference) {
                restartSystemUI(c);
                return true;
            }
        });
        screen.addPreference(restart);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        try {
            getActivity().setTitle("显示");
        } catch (Throwable ignored) {
        }
    }

    private static java.util.Set<String> hidden(Context ctx) {
        java.util.Set<String> set = new java.util.LinkedHashSet<>();
        String v = null;
        try {
            v = Settings.System.getString(ctx.getContentResolver(), Sys.PREFIX + KEY);
        } catch (Throwable ignored) {
        }
        if (v != null) {
            for (String s : v.split(",")) {
                String t = s.trim();
                if (!t.isEmpty()) {
                    set.add(t);
                }
            }
        }
        return set;
    }

    private static void onToggle(Context ctx, String slot, boolean hide) {
        java.util.Set<String> set = hidden(ctx);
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
        try {
            Settings.System.putString(ctx.getContentResolver(), Sys.PREFIX + KEY, sb.toString());
        } catch (Throwable ignored) {
        }
    }

    private static void restartSystemUI(Context ctx) {
        try {
            Intent i = new Intent("com.aosp.carrier.RESTART");
            i.setPackage("com.android.systemui");
            ctx.sendBroadcast(i);
            Toast.makeText(ctx, "系统界面已重启", Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
        }
    }
}

package com.aosp.carrier.hooks;

import android.app.Activity;
import android.app.Fragment;
import android.app.FragmentTransaction;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

import com.aosp.carrier.MainHook;

/**
 * 「图标管理」直接跳到系统自带的「系统界面调节工具」（SystemUI Tuner），
 * 不再由模块自己画列表——那套页面在 PixelOS 14 上要么和显示页重叠、要么拿不到标题栏。
 *
 * 入口是 SystemUI 导出的 {@code com.android.systemui/.DemoMode}（TunerActivity 的别名）。
 * TunerActivity 不认 :settings:show_fragment，冷启动只能落在首页，所以这里在它
 * onCreate 之后把首页换成 SubSettingsFragment(root=status_bar)——就是截图里那一列
 * 状态栏图标开关。
 */
public final class TunerJumpHook {

    /** 设置页点「图标管理」时带上的标记，只有带它才自动切到状态栏子页 */
    public static final String EXTRA = "com.aosp.carrier.ICON_TUNER";

    private static final String ACTIVITY = "com.android.systemui.tuner.TunerActivity";
    private static final String FRAGMENT = "com.android.systemui.tuner.TunerActivity$SubSettingsFragment";
    private static final String ARG_ROOT = "androidx.preference.PreferenceFragmentCompat.PREFERENCE_ROOT";

    private TunerJumpHook() {
    }

    public static void install(LoadPackageParam lp) {
        Class<?> cls = XposedHelpers.findClassIfExists(ACTIVITY, lp.classLoader);
        if (cls == null) {
            return;
        }
        // TunerActivity 是 singleTask，第二次点「图标管理」只会走 onNewIntent，
        // 所以两个入口都要拦。
        XC_MethodHook hook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                final Activity act = (Activity) param.thisObject;
                Intent it = act.getIntent();
                if (param.args.length > 0 && param.args[0] instanceof Intent) {
                    it = (Intent) param.args[0];
                }
                if (it == null || !it.getBooleanExtra(EXTRA, false)) {
                    return;
                }
                it.removeExtra(EXTRA);
                View decor = act.getWindow().peekDecorView();
                Runnable jump = new Runnable() {
                    @Override
                    public void run() {
                        openStatusBar(act);
                    }
                };
                if (decor != null) {
                    decor.post(jump);
                } else {
                    jump.run();
                }
            }
        };
        XposedHelpers.findAndHookMethod(cls, "onCreate", Bundle.class, hook);
        XposedHelpers.findAndHookMethod(cls, "onNewIntent", Intent.class, hook);
    }

    private static void openStatusBar(Activity act) {
        try {
            ClassLoader cl = act.getClassLoader();
            Fragment f = (Fragment) XposedHelpers.newInstance(
                    XposedHelpers.findClass(FRAGMENT, cl));
            Bundle args = new Bundle();
            args.putString(ARG_ROOT, "status_bar");
            f.setArguments(args);

            int cid = containerId(act);
            if (cid == 0) {
                XposedBridge.log(MainHook.TAG + " tuner container not found");
                return;
            }
            FragmentTransaction tx = act.getFragmentManager().beginTransaction();
            tx.replace(cid, f);
            tx.addToBackStack(null);
            tx.commit();
            XposedBridge.log(MainHook.TAG + " tuner jump status_bar");
        } catch (Throwable t) {
            XposedBridge.log(MainHook.TAG + " tuner jump fail: " + t);
        }
    }

    /** TunerActivity 的 fragment 容器：R.id.fragment_container，取不到就按名字递归找 */
    private static int containerId(Activity act) {
        try {
            int id = act.getResources().getIdentifier(
                    "fragment_container", "id", act.getPackageName());
            if (id != 0) {
                return id;
            }
        } catch (Throwable ignored) {
        }
        try {
            int id = findByName(act, act.findViewById(android.R.id.content));
            if (id != 0) {
                return id;
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    private static int findByName(Activity act, View v) {
        if (v == null) {
            return 0;
        }
        int id = v.getId();
        if (id != 0) {
            try {
                if ("fragment_container".equals(
                        act.getResources().getResourceEntryName(id))) {
                    return id;
                }
            } catch (Throwable ignored) {
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                int r = findByName(act, g.getChildAt(i));
                if (r != 0) {
                    return r;
                }
            }
        }
        return 0;
    }
}

package com.tvdesk.desk;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.WindowManager;

/**
 * 基础 Activity：把屏幕密度归一化到 TV 常见的 320dpi，
 * 这样 1080p（1920x1080）与 720p（1280x720）下的 dp 布局表现一致，
 * 避免部分电视盒子把 1080p 报成 160dpi 导致界面元素过小。
 */
public class BaseActivity extends Activity {

    /**
     * 最后进入前台的页面。
     * 桌面键守护用它决定把哪个页面拉回来：正在放定时音乐就拉回播放页，
     * 其余情况一律回桌面（屏保也回桌面，等于按一下桌面键退出屏保）。
     */
    static volatile Class<?> lastScreen;

    @Override
    protected void onResume() {
        super.onResume();
        lastScreen = getClass();
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(normalizeDensity(newBase));
    }

    private static Context normalizeDensity(Context base) {
        try {
            Resources res = base.getResources();
            DisplayMetrics dm = res.getDisplayMetrics();
            Configuration cfg = new Configuration(res.getConfiguration());
            int longSide = Math.max(dm.widthPixels, dm.heightPixels);
            int target;
            if (longSide >= 1800) {
                target = 320;
            } else if (longSide >= 1200) {
                target = 240;
            } else {
                target = 213;
            }
            if (cfg.densityDpi != target) {
                cfg.densityDpi = target;
                return base.createConfigurationContext(cfg);
            }
        } catch (Throwable ignored) {
            // 极端情况下退回原始 Context
        }
        return base;
    }

    protected void enterFullscreen() {
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        hideSystemUi();
    }

    protected void hideSystemUi() {
        try {
            View decor = getWindow().getDecorView();
            int flags = View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
            if (Build.VERSION.SDK_INT >= 19) {
                flags |= 0x00001000; // SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            }
            decor.setSystemUiVisibility(flags);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemUi();
        }
    }
}

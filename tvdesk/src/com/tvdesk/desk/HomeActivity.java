package com.tvdesk.desk;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.AdapterView;
import android.widget.GridView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;
import java.util.List;

/** 电视桌面主界面 */
public class HomeActivity extends BaseActivity {

    private static final String[] WEEKS = {"星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六"};

    private GridView grid;
    private AppAdapter adapter;
    private FlipClockView flipClock;
    private TextView tvHeaderDate;
    private TextView tvHeaderTime;
    private TextView tvDate;
    private TextView tvWeek;
    private TextView tvLunar;
    private TextView tvAppCount;
    private TextView tvIdle;

    /** 农历缓存（只在日期变化时重算） */
    private int lunarKey = -1;
    private String lunarCache = "";

    private final Handler handler = new Handler();
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            updateClock();
            maybeSyncNetwork();
            handler.postDelayed(this, 1000);
        }
    };
    private final Runnable idleTask = new Runnable() {
        @Override
        public void run() {
            openScreensaver();
        }
    };

    private boolean resumed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 配置被清或固件异常导致 SharedPreferences 空了时，从本地备份恢复
        ConfigBackup.restoreIfNeeded(this);
        setContentView(R.layout.activity_home);
        enterFullscreen();

        flipClock = (FlipClockView) findViewById(R.id.flipClock);
        tvHeaderDate = (TextView) findViewById(R.id.tvHeaderDate);
        tvHeaderTime = (TextView) findViewById(R.id.tvHeaderTime);
        tvDate = (TextView) findViewById(R.id.tvDate);
        tvWeek = (TextView) findViewById(R.id.tvWeek);
        tvLunar = (TextView) findViewById(R.id.tvLunar);
        tvAppCount = (TextView) findViewById(R.id.tvAppCount);
        tvIdle = (TextView) findViewById(R.id.tvIdle);

        adapter = new AppAdapter(this);
        grid = (GridView) findViewById(R.id.grid);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                launch(adapter.getItem(position));
            }
        });
        grid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                showAppOptions(adapter.getItem(position));
                return true;
            }
        });

        findViewById(R.id.btnSettings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, SettingsActivity.class));
            }
        });

        findViewById(R.id.btnSource).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSource();
            }
        });

        reloadApps(false);
        updateClock();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        enterFullscreen();
        reloadApps(false);
        updateClock();
        handler.removeCallbacks(ticker);
        handler.post(ticker);
        scheduleIdle();
        if (adapter.getCount() > 0) {
            grid.post(new Runnable() {
                @Override
                public void run() {
                    if (grid != null && !grid.hasFocus()) {
                        grid.requestFocus();
                    }
                }
            });
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        handler.removeCallbacks(ticker);
        handler.removeCallbacks(idleTask);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        scheduleIdle();
        updateClock();
    }

    // ===================== 时钟 =====================

    private void updateClock() {
        Calendar c = Calendar.getInstance();
        long nowMillis = TimeSource.now(this);
        c.setTimeInMillis(nowMillis);

        // 开机瞬间系统时间可能还是 1970-01-01，此时不显示错误时间，改为等待网络同步
        if (!TimeSource.isValid(nowMillis)) {
            flipClock.setVisibility(View.INVISIBLE);
            tvHeaderTime.setText(getString(R.string.time_syncing_short));
            tvHeaderDate.setText("");
            tvDate.setText("");
            tvWeek.setText("");
            tvLunar.setText("");
            return;
        }
        flipClock.setVisibility(View.VISIBLE);

        int hour = c.get(Calendar.HOUR_OF_DAY);
        int minute = c.get(Calendar.MINUTE);
        int second = c.get(Calendar.SECOND);
        boolean showSeconds = Prefs.showSeconds(this);

        flipClock.setShowSeconds(showSeconds);
        flipClock.setTime(hour, minute, second);
        // 显示秒时冒号随秒闪烁，否则常亮
        flipClock.setColonVisible(!showSeconds || second % 2 == 0);

        StringBuilder sb = new StringBuilder();
        sb.append(pad(hour)).append(':').append(pad(minute));
        if (showSeconds) {
            sb.append(':').append(pad(second));
        }
        tvHeaderTime.setText(sb.toString());

        int year = c.get(Calendar.YEAR);
        int month = c.get(Calendar.MONTH) + 1;
        int day = c.get(Calendar.DAY_OF_MONTH);
        tvHeaderDate.setText(year + "年" + month + "月" + day + "日");
        tvDate.setText(year + "年" + month + "月" + day + "日");
        tvWeek.setText(WEEKS[c.get(Calendar.DAY_OF_WEEK) - 1]);

        // 农历
        if (Prefs.showLunar(this)) {
            String lunar = lunarText(year, month, day);
            tvLunar.setVisibility(lunar.length() == 0 ? View.GONE : View.VISIBLE);
            tvLunar.setText(getString(R.string.lunar_prefix) + lunar);
        } else {
            tvLunar.setVisibility(View.GONE);
        }
    }

    /** 农历月日文字（按天缓存，避免每秒重算） */
    private String lunarText(int year, int month, int day) {
        int key = year * 10000 + month * 100 + day;
        if (key != lunarKey) {
            lunarKey = key;
            Lunar lunar = Lunar.fromSolar(year, month, day);
            lunarCache = lunar == null ? "" : lunar.monthDay();
        }
        return lunarCache;
    }

    private static String pad(int value) {
        return value < 10 ? "0" + value : String.valueOf(value);
    }

    /** 网络时间模式下定期后台同步；时间无效时（开机未同步）快速重试 */
    private void maybeSyncNetwork() {
        if (TimeSource.shouldSync(this)) {
            TimeSource.syncNetwork(this, null);
        }
    }

    // ===================== 应用 =====================

    private void reloadApps(boolean force) {
        List<AppInfo> list = AppRepository.load(this);
        boolean changed = adapter.setItems(list);
        if (changed || force) {
            tvAppCount.setText(getString(R.string.app_count, list.size()));
            if (list.isEmpty()) {
                Toast.makeText(this, R.string.no_apps, Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void launch(AppInfo info) {
        if (info == null) {
            return;
        }
        try {
            startActivity(AppRepository.launchIntent(info));
        } catch (Throwable t) {
            Toast.makeText(this, R.string.cant_open, Toast.LENGTH_SHORT).show();
        }
    }

    /** 长按应用：可选择隐藏图标或查看应用信息 */
    private void showAppOptions(final AppInfo info) {
        if (info == null) {
            return;
        }
        final boolean hidden = Prefs.isAppHidden(this, info.packageName);
        String hideLabel = getString(hidden ? R.string.icon_toggle_show : R.string.icon_toggle_hide);
        String[] opts = new String[]{hideLabel, getString(R.string.app_info)};
        new AlertDialog.Builder(this)
                .setTitle(info.label)
                .setItems(opts, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            boolean next = !hidden;
                            Prefs.setAppHidden(HomeActivity.this, info.packageName, next);
                            Toast.makeText(HomeActivity.this,
                                    getString(next ? R.string.icon_hidden_toast : R.string.icon_showed_toast,
                                            info.label), Toast.LENGTH_SHORT).show();
                            reloadApps(true);
                        } else {
                            openAppDetails(info);
                        }
                    }
                })
                .show();
    }

    private void openAppDetails(AppInfo info) {
        if (info == null) {
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + info.packageName));
            startActivity(intent);
        } catch (Throwable ignored) {
        }
    }

    /** 管理桌面图标 */
    private void openIconManager() {
        try {
            startActivity(new Intent(this, AppVisibilityActivity.class));
        } catch (Throwable t) {
            Toast.makeText(this, R.string.cant_open, Toast.LENGTH_SHORT).show();
        }
    }

    // ===================== 信号源 =====================

    private void openSource() {
        try {
            startActivity(new Intent(this, SourceActivity.class));
        } catch (Throwable t) {
            Toast.makeText(this, R.string.cant_open, Toast.LENGTH_SHORT).show();
        }
    }

    /** 本地视频：打开选片页 */
    private void openVideoPicker() {
        try {
            startActivity(new Intent(this, VideoPickerActivity.class));
        } catch (Throwable t) {
            Toast.makeText(this, R.string.cant_open, Toast.LENGTH_SHORT).show();
        }
    }

    /** 菜单里的一键切换主页守护 */
    private void quickToggleGuard() {
        if (!LauncherUtil.isAccessibilityEnabled(this)) {
            // 还没授权，先把开关打开，再引导去辅助功能页
            Prefs.setHomeGuard(this, true);
            if (!LauncherUtil.openAccessibilitySettings(this)) {
                Toast.makeText(this, R.string.home_guard_no_page, Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, R.string.home_guard_tip, Toast.LENGTH_LONG).show();
            }
            return;
        }
        boolean value = !Prefs.homeGuard(this);
        Prefs.setHomeGuard(this, value);
        Toast.makeText(this, value ? R.string.menu_guard_on : R.string.menu_guard_off,
                Toast.LENGTH_SHORT).show();
    }

    // ===================== 屏保 =====================

    private void scheduleIdle() {
        handler.removeCallbacks(idleTask);
        if (!Prefs.screensaverEnabled(this)) {
            tvIdle.setText(R.string.idle_off);
            return;
        }
        int minutes = Prefs.timeoutMinutes(this);
        tvIdle.setText(getString(R.string.idle_on, minutes));
        handler.postDelayed(idleTask, minutes * 60L * 1000L);
    }

    private void openScreensaver() {
        if (!resumed || isFinishing()) {
            return;
        }
        handler.removeCallbacks(idleTask);
        try {
            startActivity(new Intent(this, ScreensaverActivity.class));
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        } catch (Throwable ignored) {
        }
    }

    // ===================== 按键 =====================

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            scheduleIdle();
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN) {
            scheduleIdle();
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            showMenu();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            // 桌面不响应返回键，避免误退出
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void showMenu() {
        // 主页守护的实时状态（是否开启/是否待授权）
        String guardLabel;
        if (!LauncherUtil.isAccessibilityEnabled(this)) {
            guardLabel = getString(R.string.menu_guard_need_auth);
        } else {
            guardLabel = getString(Prefs.homeGuard(this)
                    ? R.string.menu_guard_on : R.string.menu_guard_off);
        }
        final String[] items = new String[]{
                getString(R.string.menu_source),
                getString(R.string.menu_video),
                guardLabel,
                getString(R.string.menu_manage_icons),
                getString(R.string.menu_screensaver),
                getString(R.string.menu_settings),
                getString(R.string.menu_default_home),
                getString(R.string.menu_refresh)
        };
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.menu_title);
        builder.setItems(items, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                switch (which) {
                    case 0:
                        openSource();
                        break;
                    case 1:
                        openVideoPicker();
                        break;
                    case 2:
                        quickToggleGuard();
                        break;
                    case 3:
                        openIconManager();
                        break;
                    case 4:
                        openScreensaver();
                        break;
                    case 5:
                        startActivity(new Intent(HomeActivity.this, SettingsActivity.class));
                        break;
                    case 6:
                        LauncherUtil.openDefaultHomePicker(HomeActivity.this);
                        break;
                    case 7:
                        reloadApps(true);
                        break;
                    default:
                        break;
                }
            }
        });
        builder.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dialog) {
                scheduleIdle();
            }
        });
        builder.show();
    }
}

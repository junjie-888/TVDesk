package com.tvdesk.desk;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;

/** 设置页：遥控器方向键操作 */
public class SettingsActivity extends BaseActivity {

    private LinearLayout list;
    private TextView vBoot;
    private TextView vScreensaver;
    private TextView vTimeout;
    private TextView vSeconds;
    private TextView vLunar;
    private TextView vTimeSource;
    private LinearLayout rowCustomHour;
    private LinearLayout rowCustomMinute;
    private LinearLayout rowCustomYear;
    private LinearLayout rowCustomMonth;
    private LinearLayout rowCustomDay;
    private TextView vCustomHour;
    private TextView vCustomMinute;
    private TextView vCustomYear;
    private TextView vCustomMonth;
    private TextView vCustomDay;

    private LinearLayout rowMusic;
    private LinearLayout rowGroupCount;
    private LinearLayout rowMusicDuration;
    private LinearLayout rowMusicTest;
    private TextView vMusic;
    private TextView vGroupCount;
    private TextView vMusicDuration;

    /** 每组的三个调节行（时 / 分 / 音乐），按下标对应 */
    private final LinearLayout[] rowGHour = new LinearLayout[Prefs.MAX_GROUPS];
    private final LinearLayout[] rowGMinute = new LinearLayout[Prefs.MAX_GROUPS];
    private final LinearLayout[] rowGPick = new LinearLayout[Prefs.MAX_GROUPS];
    private final TextView[] vGHour = new TextView[Prefs.MAX_GROUPS];
    private final TextView[] vGMinute = new TextView[Prefs.MAX_GROUPS];
    private final TextView[] vGPick = new TextView[Prefs.MAX_GROUPS];

    private TextView vDefaultHome;
    private TextView vHomeGuard;
    private TextView vGuardHomeOnly;
    /** 定时播放音乐的入口行（设置项已拆到独立弹窗页） */
    private TextView vMusicEntry;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        enterFullscreen();

        list = (LinearLayout) findViewById(R.id.list);
        TextView version = (TextView) findViewById(R.id.tvVersion);
        version.setText("v" + versionName());

        buildRows();
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "1.0";
        }
    }

    private void buildRows() {
        vBoot = addRow(getString(R.string.item_boot), onOff(Prefs.bootAutostart(this)),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        boolean value = !Prefs.bootAutostart(SettingsActivity.this);
                        Prefs.setBootAutostart(SettingsActivity.this, value);
                        vBoot.setText(onOff(value));
                    }
                });

        vScreensaver = addRow(getString(R.string.item_ss), onOff(Prefs.screensaverEnabled(this)),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        boolean value = !Prefs.screensaverEnabled(SettingsActivity.this);
                        Prefs.setScreensaverEnabled(SettingsActivity.this, value);
                        vScreensaver.setText(onOff(value));
                    }
                });

        vTimeout = addRow(getString(R.string.item_timeout), minutes(Prefs.timeoutMinutes(this)),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        int next = Prefs.nextTimeout(Prefs.timeoutMinutes(SettingsActivity.this));
                        Prefs.setTimeoutMinutes(SettingsActivity.this, next);
                        vTimeout.setText(minutes(next));
                    }
                });

        vSeconds = addRow(getString(R.string.item_seconds), onOff(Prefs.showSeconds(this)),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        boolean value = !Prefs.showSeconds(SettingsActivity.this);
                        Prefs.setShowSeconds(SettingsActivity.this, value);
                        vSeconds.setText(onOff(value));
                    }
                });

        vLunar = addRow(getString(R.string.item_lunar), onOff(Prefs.showLunar(this)),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        boolean value = !Prefs.showLunar(SettingsActivity.this);
                        Prefs.setShowLunar(SettingsActivity.this, value);
                        vLunar.setText(onOff(value));
                    }
                });

        // ===== 时间来源 =====
        vTimeSource = addRow(getString(R.string.item_time_source),
                timeSourceValue(Prefs.timeSource(this)),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        final int next = Prefs.nextTimeSource(Prefs.timeSource(SettingsActivity.this));
                        Prefs.setTimeSource(SettingsActivity.this, next);
                        vTimeSource.setText(timeSourceName(next));
                        refreshCustomRows();
                        if (next == TimeSource.NETWORK) {
                            vTimeSource.setText(timeSourceName(next) + " · "
                                    + getString(R.string.time_sync_syncing));
                            TimeSource.syncNetwork(SettingsActivity.this,
                                    new TimeSource.Callback() {
                                        @Override
                                        public void onResult(boolean ok) {
                                            vTimeSource.setText(timeSourceName(next) + " · "
                                                    + getString(ok ? R.string.time_sync_done
                                                    : R.string.time_sync_fallback));
                                            Toast.makeText(SettingsActivity.this,
                                                    ok ? R.string.time_sync_ok : R.string.time_sync_fail,
                                                    Toast.LENGTH_SHORT).show();
                                        }
                                    });
                        }
                    }
                });

        // ===== 自定义时间 / 日期（仅自定义模式可见）=====
        rowCustomHour = addAdjustRow(getString(R.string.item_custom_hour), new Adjust() {
            @Override
            public void adjust(int delta) {
                bumpCustomTime(Calendar.HOUR_OF_DAY, delta);
            }
        });
        rowCustomMinute = addAdjustRow(getString(R.string.item_custom_minute), new Adjust() {
            @Override
            public void adjust(int delta) {
                bumpCustomTime(Calendar.MINUTE, delta);
            }
        });
        rowCustomYear = addAdjustRow(getString(R.string.item_custom_year), new Adjust() {
            @Override
            public void adjust(int delta) {
                bumpCustomTime(Calendar.YEAR, delta);
            }
        });
        rowCustomMonth = addAdjustRow(getString(R.string.item_custom_month), new Adjust() {
            @Override
            public void adjust(int delta) {
                bumpCustomTime(Calendar.MONTH, delta);
            }
        });
        rowCustomDay = addAdjustRow(getString(R.string.item_custom_day), new Adjust() {
            @Override
            public void adjust(int delta) {
                bumpCustomTime(Calendar.DAY_OF_MONTH, delta);
            }
        });
        vCustomHour = (TextView) rowCustomHour.findViewWithTag("row_value");
        vCustomMinute = (TextView) rowCustomMinute.findViewWithTag("row_value");
        vCustomYear = (TextView) rowCustomYear.findViewWithTag("row_value");
        vCustomMonth = (TextView) rowCustomMonth.findViewWithTag("row_value");
        vCustomDay = (TextView) rowCustomDay.findViewWithTag("row_value");
        refreshCustomRows();

        // 定时播放音乐已拆到独立弹窗页，这里只留一个入口
        vMusicEntry = addRow(getString(R.string.item_music_entry), musicValue(),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        try {
                            startActivity(new Intent(SettingsActivity.this,
                                    MusicSettingsActivity.class));
                        } catch (Throwable ignored) {
                        }
                    }
                });

        addRow(getString(R.string.item_start_ss), "", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(new Intent(SettingsActivity.this, ScreensaverActivity.class));
                    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                } catch (Throwable ignored) {
                }
            }
        });

        vDefaultHome = addRow(getString(R.string.item_default_home), homeStateText(),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        LauncherUtil.openDefaultHomePicker(SettingsActivity.this);
                    }
                });

        vHomeGuard = addRow(getString(R.string.item_home_guard), homeGuardState(),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        toggleHomeGuard();
                    }
                });

        vGuardHomeOnly = addRow(getString(R.string.item_guard_home_only), guardHomeOnlyState(),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        boolean value = !Prefs.guardHomeOnly(SettingsActivity.this);
                        Prefs.setGuardHomeOnly(SettingsActivity.this, value);
                        vGuardHomeOnly.setText(guardHomeOnlyState());
                        Toast.makeText(SettingsActivity.this,
                                R.string.guard_home_only_tip, Toast.LENGTH_SHORT).show();
                    }
                });

        addRow(getString(R.string.item_about), "", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAbout();
            }
        });

        focusFirstRowLater();
    }

    /**
     * 让第一行拿到焦点。
     * onCreate 里立即 requestFocus 常常无效（窗口还没拿到焦点、ScrollView 还没测量），
     * 所以延时重试几次，确保进页面就能直接用方向键操作。
     */
    private void focusFirstRowLater() {
        final Runnable focus = new Runnable() {
            @Override
            public void run() {
                if (list == null || list.getChildCount() == 0) {
                    return;
                }
                View first = list.getChildAt(0);
                if (first.getVisibility() != View.VISIBLE) {
                    return;
                }
                if (!first.hasFocus()) {
                    first.requestFocus();
                }
            }
        };
        list.post(focus);
        list.postDelayed(focus, 150);
        list.postDelayed(focus, 450);
    }

    private String onOff(boolean value) {
        return getString(value ? R.string.on : R.string.off);
    }

    private String minutes(int value) {
        return value + " 分钟";
    }

    private String timeSourceName(int mode) {
        switch (mode) {
            case TimeSource.NETWORK:
                return getString(R.string.time_source_network);
            case TimeSource.CUSTOM:
                return getString(R.string.time_source_custom);
            default:
                return getString(R.string.time_source_system);
        }
    }

    /** 时间来源行的值：网络模式附带同步状态 */
    private String timeSourceValue(int mode) {
        String name = timeSourceName(mode);
        if (mode == TimeSource.NETWORK) {
            switch (TimeSource.syncState()) {
                case TimeSource.SYNC_OK:
                    return name + " · " + getString(R.string.time_sync_done);
                case TimeSource.SYNC_FAIL:
                    return name + " · " + getString(R.string.time_sync_fallback);
                default:
                    return name;
            }
        }
        return name;
    }

    /** 自定义时间/日期行只在自定义模式下可见 */
    private void refreshCustomRows() {
        boolean custom = Prefs.timeSource(this) == TimeSource.CUSTOM;
        int vis = custom ? View.VISIBLE : View.GONE;
        rowCustomHour.setVisibility(vis);
        rowCustomMinute.setVisibility(vis);
        rowCustomYear.setVisibility(vis);
        rowCustomMonth.setVisibility(vis);
        rowCustomDay.setVisibility(vis);
        if (custom) {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(TimeSource.now(this));
            vCustomHour.setText(pad2(c.get(Calendar.HOUR_OF_DAY)) + " 时");
            vCustomMinute.setText(pad2(c.get(Calendar.MINUTE)) + " 分");
            vCustomYear.setText(c.get(Calendar.YEAR) + " 年");
            vCustomMonth.setText((c.get(Calendar.MONTH) + 1) + " 月");
            vCustomDay.setText(c.get(Calendar.DAY_OF_MONTH) + " 日");
        }
    }

    /** 在自定义时间基础上加/减，换算成偏移量保存（时/分/年/月/日通用） */
    private void bumpCustomTime(int field, int delta) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(TimeSource.now(this));
        c.add(field, delta);
        long newTime = c.getTimeInMillis();
        TimeSource.setCustomOffset(this, newTime - System.currentTimeMillis());
        refreshCustomRows();
        // 时间基准变了，定时音乐的闹钟也要跟着重排
        if (Prefs.musicEnabled(this)) {
            MusicScheduler.schedule(this);
        }
    }

    private static String pad2(int value) {
        return value < 10 ? "0" + value : String.valueOf(value);
    }

    // ===================== 定时播放音乐 =====================

    private void buildMusicRows() {
        rowMusic = addSimpleRow(getString(R.string.item_music), musicValue(),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        boolean value = !Prefs.musicEnabled(SettingsActivity.this);
                        Prefs.setMusicEnabled(SettingsActivity.this, value);
                        if (value) {
                            // 开启时给还没选曲的组填上内置曲目，省得每组都要手动选一遍
                            fillDefaultMusic();
                            MusicScheduler.schedule(SettingsActivity.this);
                        } else {
                            MusicScheduler.cancel(SettingsActivity.this);
                        }
                        refreshMusicRows();
                    }
                });
        vMusic = (TextView) rowMusic.findViewWithTag("row_value");

        rowGroupCount = addAdjustRow(getString(R.string.item_music_group_count), new Adjust() {
            @Override
            public void adjust(int delta) {
                int next = Prefs.musicCount(SettingsActivity.this) + delta;
                if (next < 1) {
                    next = 1;
                }
                if (next > Prefs.MAX_GROUPS) {
                    next = Prefs.MAX_GROUPS;
                }
                Prefs.setMusicCount(SettingsActivity.this, next);
                fillDefaultMusic();
                afterMusicChanged();
            }
        });
        vGroupCount = (TextView) rowGroupCount.findViewWithTag("row_value");

        rowMusicDuration = addSimpleRow(getString(R.string.item_music_duration),
                musicDurationText(), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        int next = Prefs.nextMusicDuration(Prefs.musicDuration(SettingsActivity.this));
                        Prefs.setMusicDuration(SettingsActivity.this, next);
                        afterMusicChanged();
                    }
                });
        vMusicDuration = (TextView) rowMusicDuration.findViewWithTag("row_value");

        rowMusicTest = addSimpleRow(getString(R.string.item_music_test), "",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        int group = firstGroupWithMusic();
                        if (group < 0) {
                            Toast.makeText(SettingsActivity.this, R.string.music_need_file,
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        try {
                            Intent intent = new Intent(SettingsActivity.this, MusicPlayActivity.class);
                            intent.putExtra(MusicPlayActivity.EXTRA_GROUP, group);
                            startActivity(intent);
                        } catch (Throwable ignored) {
                        }
                    }
                });

        // 每组：时 / 分 / 音乐
        for (int i = 0; i < Prefs.MAX_GROUPS; i++) {
            final int group = i;

            rowGHour[i] = addAdjustRow(getString(R.string.item_music_group_hour, i + 1),
                    new Adjust() {
                        @Override
                        public void adjust(int delta) {
                            Prefs.setMusicHour(SettingsActivity.this, group,
                                    Prefs.musicHour(SettingsActivity.this, group) + delta);
                            afterMusicChanged();
                        }
                    });
            vGHour[i] = (TextView) rowGHour[i].findViewWithTag("row_value");

            rowGMinute[i] = addAdjustRow(getString(R.string.item_music_group_minute, i + 1),
                    new Adjust() {
                        @Override
                        public void adjust(int delta) {
                            Prefs.setMusicMinute(SettingsActivity.this, group,
                                    Prefs.musicMinute(SettingsActivity.this, group) + delta);
                            afterMusicChanged();
                        }
                    });
            vGMinute[i] = (TextView) rowGMinute[i].findViewWithTag("row_value");

            rowGPick[i] = addSimpleRow(getString(R.string.item_music_group_pick, i + 1), "",
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            try {
                                Intent intent = new Intent(SettingsActivity.this,
                                        MusicPickerActivity.class);
                                intent.putExtra(MusicPickerActivity.EXTRA_GROUP, group);
                                startActivity(intent);
                            } catch (Throwable ignored) {
                            }
                        }
                    });
            vGPick[i] = (TextView) rowGPick[i].findViewWithTag("row_value");
        }

        refreshMusicRows();
    }

    /** 给还没选曲的组填上内置曲目 */
    private void fillDefaultMusic() {
        int count = Prefs.musicCount(this);
        for (int i = 0; i < count; i++) {
            if (!Prefs.groupReady(this, i)) {
                Prefs.setMusicPath(this, i, MusicSource.BUILTIN_YUZHOU);
                Prefs.setMusicTitle(this, i, getString(R.string.music_builtin_title));
            }
        }
    }

    /** 第一个已选曲的组，没有返回 -1 */
    private int firstGroupWithMusic() {
        int count = Prefs.musicCount(this);
        for (int i = 0; i < count; i++) {
            if (Prefs.groupReady(this, i)) {
                return i;
            }
        }
        return -1;
    }

    /** 改时间/时长/组数后刷新显示并重排闹钟 */
    private void afterMusicChanged() {
        refreshMusicRows();
        if (Prefs.musicEnabled(this)) {
            MusicScheduler.schedule(this);
        }
    }

    /** 音乐相关行只在开启时可见；组行按当前组数显示 */
    private void refreshMusicRows() {
        boolean on = Prefs.musicEnabled(this);
        int vis = on ? View.VISIBLE : View.GONE;
        rowGroupCount.setVisibility(vis);
        rowMusicDuration.setVisibility(vis);
        rowMusicTest.setVisibility(vis);

        int count = Prefs.musicCount(this);
        vGroupCount.setText(getString(R.string.music_group_count_value, count));
        vMusicDuration.setText(musicDurationText());

        for (int i = 0; i < Prefs.MAX_GROUPS; i++) {
            int gv = (on && i < count) ? View.VISIBLE : View.GONE;
            rowGHour[i].setVisibility(gv);
            rowGMinute[i].setVisibility(gv);
            rowGPick[i].setVisibility(gv);
            if (gv == View.VISIBLE) {
                vGHour[i].setText(pad2(Prefs.musicHour(this, i)) + " 时");
                vGMinute[i].setText(pad2(Prefs.musicMinute(this, i)) + " 分");
                vGPick[i].setText(groupTitleText(i));
            }
        }
        vMusic.setText(musicValue());
    }

    private String musicValue() {
        if (!Prefs.musicEnabled(this)) {
            return getString(R.string.off);
        }
        return getString(R.string.music_groups_on, Prefs.musicCount(this),
                Prefs.musicDuration(this));
    }

    private String musicDurationText() {
        return Prefs.musicDuration(this) + " 分钟";
    }

    /** 某一组当前曲目名，过长截断 */
    private String groupTitleText(int group) {
        if (!Prefs.groupReady(this, group)) {
            return getString(R.string.music_none);
        }
        String title = Prefs.musicTitle(this, group);
        if (title.length() == 0) {
            return getString(R.string.music_none);
        }
        if (title.length() > 10) {
            title = title.substring(0, 10) + "…";
        }
        return title;
    }

    /** 默认桌面行的状态文字 */
    private String homeStateText() {
        if (!LauncherUtil.hasHomeEntry(this)) {
            return getString(R.string.home_state_unsupported);
        }
        if (LauncherUtil.isDefaultHome(this)) {
            return getString(R.string.home_state_default);
        }
        return getString(R.string.home_state_switchable, LauncherUtil.homeCount(this));
    }

    /** 桌面键守护行的状态文字 */
    private String homeGuardState() {
        if (!LauncherUtil.isAccessibilityEnabled(this)) {
            return getString(R.string.home_guard_need_auth);
        }
        return getString(Prefs.homeGuard(this) ? R.string.home_guard_on : R.string.home_guard_off);
    }

    /** 守护始终回主页行的状态文字 */
    private String guardHomeOnlyState() {
        return getString(Prefs.guardHomeOnly(this)
                ? R.string.guard_home_only_on : R.string.guard_home_only_off);
    }

    /**
     * 点击「桌面键守护」：
     * 还没授权时先把开关打开，再引导去辅助功能页面；
     * 已授权时就是普通的开/关切换。
     */
    private void toggleHomeGuard() {
        if (!LauncherUtil.isAccessibilityEnabled(this)) {
            Prefs.setHomeGuard(this, true);
            if (vHomeGuard != null) {
                vHomeGuard.setText(homeGuardState());
            }
            if (LauncherUtil.openAccessibilitySettings(this)) {
                Toast.makeText(this, R.string.home_guard_tip, Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, R.string.home_guard_no_page, Toast.LENGTH_LONG).show();
            }
            return;
        }
        boolean value = !Prefs.homeGuard(this);
        Prefs.setHomeGuard(this, value);
        if (vHomeGuard != null) {
            vHomeGuard.setText(homeGuardState());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 从定时弹窗页返回后刷新入口状态
        if (vMusicEntry != null) {
            vMusicEntry.setText(musicValue());
        }
        refreshCustomRows();
        if (vDefaultHome != null) {
            vDefaultHome.setText(homeStateText());
        }
        if (vHomeGuard != null) {
            vHomeGuard.setText(homeGuardState());
        }
        if (vGuardHomeOnly != null) {
            vGuardHomeOnly.setText(guardHomeOnlyState());
        }
        // 从子页面返回后焦点可能丢失，重新落回第一行
        if (getCurrentFocus() == null) {
            focusFirstRowLater();
        }
    }

    private TextView addRow(String title, String value, View.OnClickListener listener) {
        return (TextView) addRowInternal(title, value, listener).findViewWithTag("row_value");
    }

    private LinearLayout addSimpleRow(String title, String value, View.OnClickListener listener) {
        return addRowInternal(title, value, listener);
    }

    /** 数值调节行：OK / 右键 +1，左键 -1 */
    private LinearLayout addAdjustRow(String title, final Adjust adjust) {
        LinearLayout row = addRowInternal(title, "", null);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                adjust.adjust(1);
            }
        });
        row.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() != KeyEvent.ACTION_DOWN) {
                    return false;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    adjust.adjust(1);
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                    adjust.adjust(-1);
                    return true;
                }
                return false;
            }
        });
        return row;
    }

    private interface Adjust {
        void adjust(int delta);
    }

    private LinearLayout addRowInternal(String title, String value, View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.setting_row_bg);
        row.setFocusable(true);
        row.setClickable(true);
        int padH = dp(22);
        int padV = dp(14);
        row.setPadding(padH, padV, padH, padV);

        TextView label = new TextView(this);
        label.setText(title);
        label.setTextSize(17);
        label.setTextColor(0xFFE4EAF5);
        label.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView valueView = new TextView(this);
        valueView.setText(value);
        valueView.setTextSize(15);
        valueView.setTextColor(0xFF6EA8FF);
        valueView.setGravity(Gravity.RIGHT);
        valueView.setMinWidth(dp(110));
        valueView.setTag("row_value");

        row.addView(label);
        row.addView(valueView);

        row.setOnClickListener(listener);
        row.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN
                        && (keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                        || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)) {
                    v.performClick();
                    return true;
                }
                return false;
            }
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(9);
        list.addView(row, lp);
        return row;
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics());
    }

    private void showAbout() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.item_about);
        builder.setMessage(R.string.about_text);
        builder.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                dialog.dismiss();
            }
        });
        builder.show();
    }
}

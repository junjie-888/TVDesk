package com.tvdesk.desk;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** 信号源选择页：列出探测到的输入源入口，遥控器上下选择、OK 进入 */
public class SourceActivity extends BaseActivity {

    private LinearLayout list;
    private TextView tvEmpty;
    private List<SourceManager.Entry> entries;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_source);
        enterFullscreen();

        list = (LinearLayout) findViewById(R.id.list);
        tvEmpty = (TextView) findViewById(R.id.tvEmpty);

        TextView device = (TextView) findViewById(R.id.tvDevice);
        device.setText(Build.MODEL + " · Android " + Build.VERSION.RELEASE);

        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        enterFullscreen();
    }

    // ===================== 列表 =====================

    private void render() {
        entries = SourceManager.probe(this);
        renderList();

        // 快速探测没结果时，再跑一次全 Activity 深度扫描（能捞到没有图标的系统内部页）
        if (entries.isEmpty()) {
            tvEmpty.setText(R.string.source_scanning);
            tvEmpty.setVisibility(View.VISIBLE);
            list.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (isFinishing()) {
                        return;
                    }
                    entries = SourceManager.probeDeep(SourceActivity.this);
                    renderList();
                }
            }, 200);
        }
    }

    private void renderList() {
        list.removeAllViews();
        if (entries == null) {
            entries = SourceManager.probe(this);
        }

        // 上次用过的入口排最前，少按几下
        String lastId = Prefs.lastSource(this);
        if (lastId != null && lastId.length() > 0) {
            for (int i = 0; i < entries.size(); i++) {
                if (entries.get(i).id().equals(lastId)) {
                    if (i > 0) {
                        entries.add(0, entries.remove(i));
                    }
                    break;
                }
            }
        }

        if (entries.isEmpty()) {
            tvEmpty.setText(R.string.source_empty);
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            tvEmpty.setVisibility(View.GONE);
            // 只有设备真正能呼出系统信源面板时才显示该入口（小米电视2 等无此能力则隐藏）
            if (SourceManager.canOpenSystemPanel(this)) {
                addRow(getString(R.string.source_open_panel), getString(R.string.source_open_panel_sub),
                        getString(R.string.source_quick), new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                openSystemSourcePanel();
                            }
                        });
            }
            for (int i = 0; i < entries.size(); i++) {
                final SourceManager.Entry entry = entries.get(i);
                String tag;
                if (entry.id().equals(lastId)) {
                    tag = getString(R.string.source_last);
                } else if (entry.standard) {
                    tag = getString(R.string.source_std);
                } else if (entry.score >= 800) {
                    tag = getString(R.string.source_known);
                } else {
                    tag = "";
                }
                addRow(entry.label, entry.pkg, tag, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openEntry(entry);
                    }
                });
            }
        }

        addRow(getString(R.string.source_rescan), "", "", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                render();
                Toast.makeText(SourceActivity.this, R.string.source_rescanned,
                        Toast.LENGTH_SHORT).show();
            }
        });

        addRow(getString(R.string.source_sys_settings), getString(R.string.source_sys_settings_sub),
                "", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        try {
                            startActivity(new Intent(Settings.ACTION_SETTINGS));
                        } catch (Throwable t) {
                            Toast.makeText(SourceActivity.this, R.string.cant_open,
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                });

        list.post(new Runnable() {
            @Override
            public void run() {
                if (list.getChildCount() > 0) {
                    list.getChildAt(0).requestFocus();
                }
            }
        });
    }

    private void openEntry(SourceManager.Entry entry) {
        if (SourceManager.open(this, entry)) {
            Prefs.setLastSource(this, entry.id());
            finish();
        } else {
            Toast.makeText(this, R.string.source_fail, Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * 呼出电视系统自带的信源选择面板。
     *
     * 部分定制固件（TCL）的系统信源界面会校验调用者签名，第三方应用直接
     * startActivity 会被静默拒绝；而 input keyevent 需要 shell 组权限，
     * 普通应用也发不了。可靠的做法是拉起固件自己的 ShowWindowService，
     * 由系统 UID 弹出信源面板。
     */
    private void openSystemSourcePanel() {
        if (SourceManager.openSourcePanel(this)) {
            return;
        }
        if (!SourceManager.openSystemPanel(this)) {
            Toast.makeText(this, R.string.source_fail, Toast.LENGTH_SHORT).show();
        }
    }

    private void addRow(String title, String subtitle, String tag, View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.setting_row_bg);
        row.setFocusable(true);
        row.setClickable(true);
        int padH = dp(22);
        int padV = dp(13);
        row.setPadding(padH, padV, padH, padV);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView label = new TextView(this);
        label.setText(title);
        label.setTextSize(17);
        label.setTextColor(0xFFE4EAF5);
        texts.addView(label);

        if (subtitle != null && subtitle.length() > 0) {
            TextView sub = new TextView(this);
            sub.setText(subtitle);
            sub.setTextSize(12);
            sub.setTextColor(0xFF6E7A8E);
            sub.setPadding(0, dp(3), 0, 0);
            texts.addView(sub);
        }

        row.addView(texts);

        if (tag != null && tag.length() > 0) {
            TextView tagView = new TextView(this);
            tagView.setText(tag);
            tagView.setTextSize(12);
            tagView.setTextColor(0xFF6EA8FF);
            tagView.setGravity(Gravity.RIGHT);
            row.addView(tagView);
        }

        row.setOnClickListener(listener);
        row.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN
                        && keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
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
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics());
    }

    // ===================== 诊断 =====================

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            showDiagnostics();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void showDiagnostics() {
        StringBuilder sb = new StringBuilder();
        sb.append("设备：").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
        sb.append("系统：Android ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n\n");

        boolean std = SourceManager.hasSystemPanel(this);
        sb.append("标准入口 VIEW_INPUTS：").append(std ? "可用" : "不可用").append('\n');
        sb.append("探测到入口：").append(entries == null ? 0 : entries.size()).append(" 个\n");

        if (entries != null && !entries.isEmpty()) {
            sb.append('\n');
            for (int i = 0; i < entries.size(); i++) {
                SourceManager.Entry e = entries.get(i);
                sb.append(i + 1).append(". ").append(e.label).append('\n');
                sb.append("   ").append(e.pkg).append('\n');
                sb.append("   ").append(e.cls).append('\n');
            }
        } else {
            sb.append("\n没有找到信号源入口。\n");
            sb.append("可以到「系统设置」里找「输入源 / 信号源」，\n");
            sb.append("或用遥控器上的「信号源」键。\n");
        }

        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(R.string.source_diag);
        b.setMessage(sb.toString());
        b.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                dialog.dismiss();
            }
        });
        b.show();
    }
}

package com.tvdesk.desk;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.TextView;

/**
 * 电视遥控器友好的屏幕字符键盘：方向键选字符、OK 追加、BACK 删除、MENU 切换字符集。
 * 用于无软输入法的 Android TV 输入 SMB 地址 / 用户名 / 密码。
 */
public class SoftKeyDialog extends Dialog {

    private static final String[] SETS = {
            "abcdefghijklmnopqrstuvwxyz",
            "ABCDEFGHIJKLMNOPQRSTUVWXYZ",
            "0123456789 .:/\\@_-~!$%^&*()+[]"
    };

    public interface Callback {
        void onInput(String text);
        void onDelete();
        void onClear();
    }

    private final Callback callback;
    private final TextView tvPreview;
    private GridView grid;
    private String current;
    private int setIndex = 0;
    private StringBuilder typed = new StringBuilder();
    private KeyAdapter adapter;

    public SoftKeyDialog(Context ctx, String title, String initial, Callback cb) {
        super(ctx, android.R.style.Theme_Dialog);
        this.callback = cb;
        this.setTitle(title);
        if (initial != null) {
            typed.append(initial);
        }
        tvPreview = new TextView(ctx);
        tvPreview.setTextSize(18);
        tvPreview.setTextColor(0xFFE3EAF6);
        tvPreview.setPadding(24, 18, 24, 12);
        tvPreview.setMinHeight(60);
        tvPreview.setBackgroundColor(0xFF141C2C);
        refreshPreview();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        android.widget.LinearLayout root = new android.widget.LinearLayout(getContext());
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF1B2437);
        root.addView(tvPreview);

        grid = new GridView(getContext());
        grid.setNumColumns(9);
        grid.setHorizontalSpacing(4);
        grid.setVerticalSpacing(8);
        grid.setPadding(20, 12, 20, 12);
        grid.setSelector(R.drawable.item_selector);
        adapter = new KeyAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view,
                                    int position, long id) {
                if (adapter != null && position >= 0 && position < adapter.getCount()) {
                    handleKey(adapter.getItem(position));
                }
            }
        });
        root.addView(grid, new android.widget.LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0));
        updateGridHeight();

        TextView foot = new TextView(getContext());
        foot.setText("OK 输入 · DEL 删除 · MENU 切换字符集 · BACK 关闭");
        foot.setTextSize(12);
        foot.setTextColor(0xFF7C8AA1);
        foot.setPadding(24, 4, 24, 16);
        root.addView(foot);
        setContentView(root);
        grid.setSelection(0);
        grid.requestFocus();
    }

    /** 按下一个键：字符追加 / 清空 / 切换字符集 / 完成 */
    private void handleKey(String key) {
        if ("清空".equals(key)) {
            typed.setLength(0);
            callback.onClear();
        } else if ("切换".equals(key)) {
            setCharSet(setIndex + 1);
            grid.requestFocus();
            return;
        } else if ("完成".equals(key)) {
            dismiss();
            return;
        } else {
            typed.append(key);
            callback.onInput(typed.toString());
        }
        refreshPreview();
    }

    private void refreshPreview() {
        String s = typed.toString();
        tvPreview.setText(s.length() > 0 ? s : "（空）");
    }

    /** 按字符数量动态计算键盘高度，避免最后一行被裁掉 */
    private void updateGridHeight() {
        if (grid == null || adapter == null) {
            return;
        }
        int cols = 9;
        int rows = (adapter.getCount() + cols - 1) / cols;
        float density = getContext().getResources().getDisplayMetrics().density;
        int cell = (int) (48 * density);
        int spacing = (int) (8 * density);
        int padding = (int) (24 * density);
        int h = rows * cell + Math.max(0, rows - 1) * spacing + padding;
        ViewGroup.LayoutParams lp = grid.getLayoutParams();
        if (lp != null) {
            lp.height = h;
            grid.setLayoutParams(lp);
        }
    }

    private void setCharSet(int index) {
        setIndex = index % SETS.length;
        current = SETS[setIndex];
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
        updateGridHeight();
        grid.setSelection(0);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN) {
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            setCharSet(setIndex + 1);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            dismiss();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DEL) {
            if (typed.length() > 0) {
                typed.deleteCharAt(typed.length() - 1);
                refreshPreview();
                callback.onDelete();
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private class KeyAdapter extends BaseAdapter {
        KeyAdapter() {
            current = SETS[setIndex];
        }

        @Override
        public int getCount() {
            return current.length() + 3;
        }

        @Override
        public String getItem(int position) {
            if (position < current.length()) {
                return String.valueOf(current.charAt(position));
            }
            if (position == current.length()) {
                return "切换";
            }
            if (position == current.length() + 1) {
                return "清空";
            }
            return "完成";
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            TextView v = (TextView) convertView;
            if (v == null) {
                v = new TextView(getContext());
                v.setGravity(android.view.Gravity.CENTER);
                v.setTextSize(18);
                v.setTextColor(0xFFE3EAF6);
                v.setBackgroundResource(R.drawable.btn_selector);
                float density = getContext().getResources().getDisplayMetrics().density;
                int h = (int) (48 * density);
                v.setLayoutParams(new android.widget.AbsListView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, h));
            }
            v.setText(getItem(position));
            return v;
        }
    }
}

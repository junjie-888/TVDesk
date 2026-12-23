package com.tvdesk.desk;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.util.List;

/**
 * 管理桌面图标：列出全部应用，点击某一项在「显示 / 隐藏」之间切换。
 * 隐藏的应用从桌面移除，但仍可从这里恢复。
 */
public class AppVisibilityActivity extends BaseActivity {

    private ListView listView;
    private List<AppInfo> apps;
    private AppAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_icon_manager);
        enterFullscreen();

        ((TextView) findViewById(R.id.tvIconCount))
                .setText(getString(R.string.icon_manager_count, 0, 0));

        listView = (ListView) findViewById(R.id.lvIcons);

        adapter = new AppAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                AppInfo info = apps.get(position);
                boolean nowHidden = Prefs.isAppHidden(AppVisibilityActivity.this, info.packageName);
                Prefs.setAppHidden(AppVisibilityActivity.this, info.packageName, !nowHidden);
                adapter.notifyDataSetChanged();
                refreshCount();
            }
        });

        apps = AppRepository.load(this, false);
        adapter.notifyDataSetChanged();
        refreshCount();
        if (!apps.isEmpty()) {
            listView.requestFocus();
        }
    }

    private void refreshCount() {
        int total = apps == null ? 0 : apps.size();
        int shown = 0;
        if (apps != null) {
            for (AppInfo info : apps) {
                if (!Prefs.isAppHidden(this, info.packageName)) {
                    shown++;
                }
            }
        }
        ((TextView) findViewById(R.id.tvIconCount))
                .setText(getString(R.string.icon_manager_count, shown, total));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (apps != null && adapter != null) {
            adapter.notifyDataSetChanged();
            refreshCount();
        }
    }

    private class AppAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return apps == null ? 0 : apps.size();
        }

        @Override
        public Object getItem(int position) {
            return apps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView;
            if (view == null) {
                view = LayoutInflater.from(AppVisibilityActivity.this)
                        .inflate(R.layout.item_music, parent, false);
            }
            AppInfo info = apps.get(position);
            TextView title = (TextView) view.findViewById(R.id.tvItemTitle);
            TextView sub = (TextView) view.findViewById(R.id.tvItemSub);
            title.setText(info.label);
            boolean hidden = Prefs.isAppHidden(AppVisibilityActivity.this, info.packageName);
            sub.setText(getString(hidden ? R.string.icon_hidden : R.string.icon_visible)
                    + "　·　" + info.packageName);
            title.setTextColor(hidden ? 0xFF6B7688 : 0xFFE4EAF5);
            return view;
        }
    }
}

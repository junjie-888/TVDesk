package com.tvdesk.desk;

import android.database.Cursor;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 音乐文件选择：优先用 MediaStore 查询，查不到则直接扫描存储目录。
 * 结果保存为绝对路径，供 MediaPlayer 直接播放。
 */
public class MusicPickerActivity extends BaseActivity {

    /** 选中的音乐写回哪一组 */
    public static final String EXTRA_GROUP = "group";

    private static final String[] EXTS = {".mp3", ".m4a", ".aac", ".wav", ".flac", ".ogg", ".ape", ".wma"};
    private static final int MAX_FILES = 500;

    private ListView listView;
    private TextView tvCount;
    private TextView tvEmpty;

    private int group;

    private final List<Item> items = new ArrayList<Item>();
    private MusicAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_music_picker);
        enterFullscreen();

        group = Prefs.clampGroup(getIntent() == null ? 0
                : getIntent().getIntExtra(EXTRA_GROUP, 0));

        listView = (ListView) findViewById(R.id.lvMusic);
        tvCount = (TextView) findViewById(R.id.tvMusicCount);
        tvEmpty = (TextView) findViewById(R.id.tvMusicEmpty);

        adapter = new MusicAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                choose(items.get(position));
            }
        });

        load();
    }

    private void load() {
        tvCount.setText(R.string.music_scanning);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Item> found = scan();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        items.clear();
                        items.addAll(found);
                        adapter.notifyDataSetChanged();
                        tvCount.setText(getString(R.string.music_count, items.size()));
                        tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                        if (!items.isEmpty()) {
                            listView.requestFocus();
                        }
                    }
                });
            }
        }).start();
    }

    private List<Item> scan() {
        List<Item> result = new ArrayList<Item>();
        Set<String> seen = new HashSet<String>();

        // 0) 内置曲目固定排在最前，不依赖外部存储
        result.add(new Item(getString(R.string.music_builtin_title),
                MusicSource.BUILTIN_YUZHOU, getString(R.string.music_builtin_sub)));
        seen.add(MusicSource.BUILTIN_YUZHOU);

        // 1) MediaStore
        Cursor c = null;
        try {
            String[] proj = {
                    MediaStore.Audio.Media.TITLE,
                    MediaStore.Audio.Media.DATA
            };
            c = getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    proj, null, null, MediaStore.Audio.Media.TITLE + " ASC");
            if (c != null) {
                int iTitle = c.getColumnIndex(MediaStore.Audio.Media.TITLE);
                int iData = c.getColumnIndex(MediaStore.Audio.Media.DATA);
                while (c.moveToNext() && result.size() < MAX_FILES) {
                    String path = iData >= 0 ? c.getString(iData) : null;
                    String title = iTitle >= 0 ? c.getString(iTitle) : null;
                    if (path == null || path.length() == 0) {
                        continue;
                    }
                    if (!seen.add(path)) {
                        continue;
                    }
                    result.add(new Item(title == null || title.length() == 0
                            ? new File(path).getName() : title, path));
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) {
                try {
                    c.close();
                } catch (Throwable ignored) {
                }
            }
        }

        // 2) 目录扫描（MediaStore 未收录时兜底）。结果里至少已有内置曲目，所以用 <=1 判断
        if (result.size() <= 1) {
            for (File root : roots()) {
                walk(root, 0, result, seen);
                if (result.size() >= MAX_FILES) {
                    break;
                }
            }
            // 文件系统扫描顺序不固定，把内置曲目留在最前，其余按名称排
            if (result.size() > 1) {
                List<Item> rest = new ArrayList<Item>(result.subList(1, result.size()));
                Collections.sort(rest, new Comparator<Item>() {
                    @Override
                    public int compare(Item a, Item b) {
                        return a.title.compareToIgnoreCase(b.title);
                    }
                });
                result.subList(1, result.size()).clear();
                result.addAll(rest);
            }
        }
        return result;
    }

    private List<File> roots() {
        List<File> list = new ArrayList<File>();
        try {
            File ext = Environment.getExternalStorageDirectory();
            if (ext != null && ext.exists()) {
                list.add(ext);
            }
        } catch (Throwable ignored) {
        }
        File storage = new File("/storage");
        File[] children = storage.listFiles();
        if (children != null) {
            for (File f : children) {
                String name = f.getName();
                if (name.equals("emulated") || name.equals("self") || name.equals("sdcard0")) {
                    continue;
                }
                if (f.isDirectory() && f.canRead()) {
                    list.add(f);
                }
            }
        }
        return list;
    }

    private void walk(File dir, int depth, List<Item> out, Set<String> seen) {
        if (depth > 4 || out.size() >= MAX_FILES) {
            return;
        }
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File f : files) {
            if (out.size() >= MAX_FILES) {
                return;
            }
            String name = f.getName();
            if (name.startsWith(".")) {
                continue;
            }
            if (f.isDirectory()) {
                walk(f, depth + 1, out, seen);
            } else if (isAudio(name) && seen.add(f.getAbsolutePath())) {
                out.add(new Item(name, f.getAbsolutePath()));
            }
        }
    }

    private static boolean isAudio(String name) {
        String lower = name.toLowerCase();
        for (String ext : EXTS) {
            if (lower.endsWith(ext)) {
                return true;
            }
        }
        return false;
    }

    private void choose(Item item) {
        Prefs.setMusicPath(this, group, item.path);
        Prefs.setMusicTitle(this, group, item.title);
        // 选好文件后自动开启定时音乐（避免用户再手动开关）
        Prefs.setMusicEnabled(this, true);
        MusicScheduler.schedule(this);
        Toast.makeText(this, getString(R.string.music_selected, item.title), Toast.LENGTH_SHORT).show();
        finish();
    }

    private static class Item {
        final String title;
        final String path;
        final String sub;

        Item(String title, String path) {
            this(title, path, path);
        }

        Item(String title, String path, String sub) {
            this.title = title;
            this.path = path;
            this.sub = sub;
        }
    }

    private class MusicAdapter extends BaseAdapter {

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public Object getItem(int position) {
            return items.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView;
            if (view == null) {
                view = LayoutInflater.from(MusicPickerActivity.this)
                        .inflate(R.layout.item_music, parent, false);
            }
            Item item = items.get(position);
            TextView title = (TextView) view.findViewById(R.id.tvItemTitle);
            TextView sub = (TextView) view.findViewById(R.id.tvItemSub);
            title.setText(item.title);
            sub.setText(item.sub);
            return view;
        }
    }
}

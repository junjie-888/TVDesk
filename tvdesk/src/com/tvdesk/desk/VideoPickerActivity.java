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

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 本地视频选择：优先用 MediaStore 查询，查不到则直接扫描存储目录。
 * 选中后把绝对路径交给 VideoPlayActivity 全屏播放。
 */
public class VideoPickerActivity extends BaseActivity {

    public static final String EXTRA_PATH = "path";
    public static final String EXTRA_TITLE = "title";

    private static final String[] EXTS = {
            ".mp4", ".mkv", ".avi", ".mov", ".rmvb", ".rm", ".flv",
            ".wmv", ".ts", ".m2ts", ".3gp", ".webm", ".m4v", ".vob", ".mpg", ".mpeg"
    };
    private static final int MAX_FILES = 500;

    private ListView listView;
    private TextView tvCount;
    private TextView tvEmpty;

    private final List<Item> items = new ArrayList<Item>();
    private VideoAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_video_picker);
        enterFullscreen();

        listView = (ListView) findViewById(R.id.lvVideo);
        tvCount = (TextView) findViewById(R.id.tvVideoCount);
        tvEmpty = (TextView) findViewById(R.id.tvVideoEmpty);

        adapter = new VideoAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                play(items.get(position));
            }
        });

        load();
    }

    private void load() {
        tvCount.setText(R.string.video_scanning);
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
                        tvCount.setText(getString(R.string.video_count, items.size()));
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

        // 1) MediaStore
        Cursor c = null;
        try {
            String[] proj = {
                    MediaStore.Video.Media.TITLE,
                    MediaStore.Video.Media.DATA
            };
            c = getContentResolver().query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    proj, null, null, MediaStore.Video.Media.TITLE + " ASC");
            if (c != null) {
                int iTitle = c.getColumnIndex(MediaStore.Video.Media.TITLE);
                int iData = c.getColumnIndex(MediaStore.Video.Media.DATA);
                while (c.moveToNext() && result.size() < MAX_FILES) {
                    String path = iData >= 0 ? c.getString(iData) : null;
                    String title = iTitle >= 0 ? c.getString(iTitle) : null;
                    if (path == null || path.length() == 0 || !seen.add(path)) {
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

        // 2) MediaStore 没收录时直接扫目录（含 U 盘）
        for (File root : roots()) {
            walk(root, 0, result, seen);
            if (result.size() >= MAX_FILES) {
                break;
            }
        }
        Collections.sort(result, new Comparator<Item>() {
            @Override
            public int compare(Item a, Item b) {
                return a.title.compareToIgnoreCase(b.title);
            }
        });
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
            } else if (isVideo(name) && seen.add(f.getAbsolutePath())) {
                out.add(new Item(name, f.getAbsolutePath()));
            }
        }
    }

    private static boolean isVideo(String name) {
        String lower = name.toLowerCase();
        for (String ext : EXTS) {
            if (lower.endsWith(ext)) {
                return true;
            }
        }
        return false;
    }

    private void play(Item item) {
        android.content.Intent intent = new android.content.Intent(this, VideoPlayActivity.class);
        intent.putExtra(EXTRA_PATH, item.path);
        intent.putExtra(EXTRA_TITLE, item.title);
        try {
            startActivity(intent);
        } catch (Throwable t) {
            android.widget.Toast.makeText(this, R.string.video_play_fail,
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private static class Item {
        final String title;
        final String path;

        Item(String title, String path) {
            this.title = title;
            this.path = path;
        }
    }

    private class VideoAdapter extends BaseAdapter {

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
                view = LayoutInflater.from(VideoPickerActivity.this)
                        .inflate(R.layout.item_music, parent, false);
            }
            Item item = items.get(position);
            TextView title = (TextView) view.findViewById(R.id.tvItemTitle);
            TextView sub = (TextView) view.findViewById(R.id.tvItemSub);
            title.setText(item.title);
            sub.setText(item.path);
            return view;
        }
    }
}

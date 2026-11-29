package com.tvdesk.desk;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 应用网格适配器 */
public class AppAdapter extends BaseAdapter {

    private final LayoutInflater inflater;
    private final Drawable defaultIcon;
    private final List<AppInfo> items = new ArrayList<AppInfo>();

    public AppAdapter(Context ctx) {
        inflater = LayoutInflater.from(ctx);
        Drawable d = null;
        try {
            d = ctx.getPackageManager().getDefaultActivityIcon();
        } catch (Throwable ignored) {
        }
        defaultIcon = d;
    }

    /** @return true 表示列表内容发生了变化 */
    public boolean setItems(List<AppInfo> list) {
        boolean changed = list.size() != items.size();
        if (!changed) {
            for (int i = 0; i < list.size(); i++) {
                if (!list.get(i).packageName.equals(items.get(i).packageName)) {
                    changed = true;
                    break;
                }
            }
        }
        if (changed) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }
        return changed;
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public AppInfo getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_app, parent, false);
            holder = new ViewHolder();
            holder.icon = (ImageView) convertView.findViewById(R.id.ivIcon);
            holder.name = (TextView) convertView.findViewById(R.id.tvName);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }
        AppInfo info = items.get(position);
        holder.name.setText(info.label);
        holder.icon.setImageDrawable(info.icon != null ? info.icon : defaultIcon);
        return convertView;
    }

    private static class ViewHolder {
        ImageView icon;
        TextView name;
    }
}

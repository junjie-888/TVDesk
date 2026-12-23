package com.tvdesk.desk;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * 局域网共享视频：
 *  - 顶部菜单：自动扫描（DLNA）、手动 SMB、已保存连接
 *  - SMB 连接表单：地址/用户名/密码，加密保存到本地
 *  - 文件列表：目录可进入，视频点击播放
 */
public class NetShareActivity extends BaseActivity {

    private static final int MODE_MENU = 0;
    private static final int MODE_FORM = 1;
    private static final int MODE_LIST = 2;

    private TextView tvTitle;
    private TextView tvStatus;
    private TextView tvHint;
    private ListView lvList;
    private LinearLayout panelForm;
    private TextView etPath;
    private TextView etUser;
    private TextView etPass;
    private TextView btnConnect;
    private TextView btnScan;
    private LinearLayout qrPanel;
    private ImageView ivQr;
    private TextView tvQrUrl;
    private QrInputServer qrServer;

    private int mode = MODE_MENU;
    private List<NetShare.Item> items = new ArrayList<NetShare.Item>();
    private MenuAdapter adapter;
    private String currentSmbPath;
    private String currentSmbUser;
    private String currentSmbPass;
    private boolean busy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_netshare);
        enterFullscreen();

        tvTitle = (TextView) findViewById(R.id.tvTitle);
        tvStatus = (TextView) findViewById(R.id.tvStatus);
        tvHint = (TextView) findViewById(R.id.tvHint);
        lvList = (ListView) findViewById(R.id.lvList);
        panelForm = (LinearLayout) findViewById(R.id.panelForm);
        etPath = (TextView) findViewById(R.id.etPath);
        etUser = (TextView) findViewById(R.id.etUser);
        etPass = (TextView) findViewById(R.id.etPass);
        // 密码显示为圆点
        etPass.setTransformationMethod(
                android.text.method.PasswordTransformationMethod.getInstance());
        btnConnect = (TextView) findViewById(R.id.btnConnect);
        btnScan = (TextView) findViewById(R.id.btnScan);
        qrPanel = (LinearLayout) findViewById(R.id.qrPanel);
        ivQr = (ImageView) findViewById(R.id.ivQr);
        tvQrUrl = (TextView) findViewById(R.id.tvQrUrl);

        btnScan.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startInlineQr();
            }
        });

        adapter = new MenuAdapter();
        lvList.setAdapter(adapter);
        lvList.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (mode == MODE_LIST) {
                    openItem(items.get(position));
                } else {
                    onMenuClick(position);
                }
            }
        });

        btnConnect.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                connectSmb();
            }
        });

        setupFormNav();

        // 遥控器友好：聚焦输入框时可用屏幕字符键盘（按 MENU 呼出）
        showMenu();
    }

    /** 上下键在 共享地址 → 用户名 → 密码 → 按钮 之间切换焦点 */
    private void setupFormNav() {
        etPath.setNextFocusUpId(R.id.etPath);
        etPath.setNextFocusDownId(R.id.etUser);
        etUser.setNextFocusUpId(R.id.etPath);
        etUser.setNextFocusDownId(R.id.etPass);
        etPass.setNextFocusUpId(R.id.etUser);
        etPass.setNextFocusDownId(R.id.btnConnect);
        btnConnect.setNextFocusUpId(R.id.etPass);
        btnConnect.setNextFocusRightId(R.id.btnScan);
        btnConnect.setNextFocusDownId(R.id.btnConnect);
        btnScan.setNextFocusUpId(R.id.etPass);
        btnScan.setNextFocusLeftId(R.id.btnConnect);
        btnScan.setNextFocusRightId(R.id.btnScan);
        btnScan.setNextFocusDownId(R.id.btnScan);
    }

    private void showMenu() {
        mode = MODE_MENU;
        stopQrServer();
        qrPanel.setVisibility(View.GONE);
        lvList.setVisibility(View.VISIBLE);
        panelForm.setVisibility(View.GONE);
        tvTitle.setText(R.string.net_title);
        tvHint.setText(R.string.net_hint);
        tvStatus.setText("");
        items.clear();
        items.add(new NetShare.Item(getString(R.string.net_scan_dlna), "dlna", false, 0, true));
        items.add(new NetShare.Item(getString(R.string.net_manual_smb), "smb", false, 0, true));
        if (NetPrefs.hasSmb(this)) {
            items.add(new NetShare.Item(getString(R.string.net_saved_smb)
                    + "：" + NetPrefs.smbPath(this), "saved", false, 0, true));
        }
        adapter.notifyDataSetChanged();
        lvList.requestFocus();
        lvList.setSelection(0);
    }

    private void onMenuClick(int pos) {
        if (pos < 0 || pos >= items.size()) {
            return;
        }
        String action = items.get(pos).url;
        if ("dlna".equals(action)) {
            scanDlna();
        } else if ("smb".equals(action)) {
            showForm(false);
        } else if ("saved".equals(action)) {
            connectSmb(NetPrefs.smbPath(this), NetPrefs.smbUser(this), NetPrefs.smbPass(this));
        }
    }

    private void scanDlna() {
        if (busy) {
            return;
        }
        busy = true;
        mode = MODE_LIST;
        tvTitle.setText(R.string.net_scan_dlna);
        tvStatus.setText(R.string.net_scanning);
        tvHint.setText("正在搜索同一局域网内的 DLNA / UPnP 媒体共享…");
        items.clear();
        adapter.notifyDataSetChanged();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<NetShare.Item> found = NetShare.browseDlna(3500);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        busy = false;
                        items.clear();
                        items.addAll(found);
                        adapter.notifyDataSetChanged();
                        tvStatus.setText(getString(R.string.net_found, found.size()));
                        if (found.isEmpty()) {
                            tvHint.setText(R.string.net_dlna_empty);
                        } else {
                            tvHint.setText(R.string.net_list_hint);
                            lvList.requestFocus();
                        }
                    }
                });
            }
        }).start();
    }

    private void showForm(boolean saved) {
        mode = MODE_FORM;
        lvList.setVisibility(View.GONE);
        panelForm.setVisibility(View.VISIBLE);
        tvTitle.setText(R.string.net_manual_smb);
        tvHint.setText(R.string.net_form_hint);
        tvStatus.setText("");
        etPath.setText(saved ? NetPrefs.smbPath(this) : "");
        etUser.setText(saved ? NetPrefs.smbUser(this) : "");
        etPass.setText("");
        btnConnect.requestFocus();
        // 进入表单即在「扫码输入」下方直接显示二维码，手机扫码即可填写
        startInlineQr();
    }

    private void connectSmb() {
        connectSmb(etPath.getText().toString(), etUser.getText().toString(),
                etPass.getText().toString());
    }

    private void connectSmb(final String path, final String user, final String pass) {
        if (path == null || path.trim().length() == 0) {
            Toast.makeText(this, R.string.net_need_path, Toast.LENGTH_SHORT).show();
            return;
        }
        if (busy) {
            return;
        }
        busy = true;
        mode = MODE_LIST;
        lvList.setVisibility(View.VISIBLE);
        panelForm.setVisibility(View.GONE);
        tvTitle.setText(path);
        tvStatus.setText(R.string.net_connecting);
        tvHint.setText(R.string.net_list_hint);
        items.clear();
        adapter.notifyDataSetChanged();
        currentSmbPath = NetShare.normalizeSmbPath(path);
        currentSmbUser = user;
        currentSmbPass = pass;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<NetShare.Item> found = NetShare.listSmb(path, user, pass);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            busy = false;
                            items.clear();
                            items.addAll(found);
                            adapter.notifyDataSetChanged();
                            tvStatus.setText(getString(R.string.net_found, found.size()));
                            // 连接成功才加密保存凭据
                            NetPrefs.saveSmb(NetShareActivity.this, path, user, pass);
                            lvList.requestFocus();
                        }
                    });
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            busy = false;
                            tvStatus.setText("");
                            Toast.makeText(NetShareActivity.this,
                                    getString(R.string.net_fail) + "\n" + t.getMessage(),
                                    Toast.LENGTH_LONG).show();
                            showForm(true);
                            // 保留刚才填写的地址/账号，方便修改后重试
                            etPath.setText(path);
                            etUser.setText(user);
                            etPass.setText(pass);
                        }
                    });
                }
            }
        }).start();
    }

    private void openItem(NetShare.Item item) {
        if (item == null) {
            return;
        }
        if (item.isDir) {
            if (!item.isNetwork) {
                return;
            }
            // SMB 子目录
            currentSmbPath = item.url;
            if (item.auth != null) {
                String[] up = item.auth.split("\n", -1);
                if (up.length >= 2) {
                    currentSmbUser = up[0];
                    currentSmbPass = up[1];
                }
            }
            busy = true;
            tvStatus.setText(R.string.net_connecting);
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        final List<NetShare.Item> found = NetShare.listSmb(
                                currentSmbPath, currentSmbUser, currentSmbPass);
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                busy = false;
                                items.clear();
                                items.addAll(found);
                                adapter.notifyDataSetChanged();
                                tvTitle.setText(currentSmbPath);
                                tvStatus.setText(getString(R.string.net_found, found.size()));
                                lvList.setSelection(0);
                            }
                        });
                    } catch (Throwable t) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                busy = false;
                                tvStatus.setText("");
                                Toast.makeText(NetShareActivity.this, R.string.net_fail,
                                        Toast.LENGTH_SHORT).show();
                            }
                        });
                    }
                }
            }).start();
            return;
        }
        // 视频：SMB 需要起本地代理
        String playUrl = item.url;
        if (item.url != null && item.url.startsWith("smb://")) {
            String auth = currentSmbUser + "\n" + currentSmbPass;
            if (item.auth != null) {
                auth = item.auth;
            }
            playUrl = NetShare.startSmbProxy(item.url, auth);
            if (playUrl == null) {
                Toast.makeText(this, R.string.video_play_fail, Toast.LENGTH_SHORT).show();
                return;
            }
        }
        Intent intent = new Intent(this, VideoPlayActivity.class);
        intent.putExtra(VideoPlayActivity.EXTRA_PATH, playUrl);
        intent.putExtra(VideoPlayActivity.EXTRA_TITLE, item.title);
        startActivity(intent);
    }

    /** 在表单「扫码输入」按钮下方直接显示二维码（不弹窗），手机提交后自动回填 */
    private void startInlineQr() {
        stopQrServer();
        qrPanel.setVisibility(View.GONE);
        qrServer = new QrInputServer(new QrInputServer.ResultCallback() {
            @Override
            public void onReceived(final String path, final String user, final String pass) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        etPath.setText(path);
                        etUser.setText(user);
                        etPass.setText(pass);
                        stopQrServer();
                        qrPanel.setVisibility(View.GONE);
                        Toast.makeText(NetShareActivity.this, R.string.net_scan_got,
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
        String url = qrServer.start(this);
        if (url == null) {
            stopQrServer();
            Toast.makeText(this, R.string.net_scan_fail, Toast.LENGTH_SHORT).show();
            return;
        }
        Bitmap bm = QrInputServer.qrBitmap(url, 360);
        if (bm == null) {
            stopQrServer();
            Toast.makeText(this, R.string.net_scan_fail, Toast.LENGTH_SHORT).show();
            return;
        }
        ivQr.setImageBitmap(bm);
        tvQrUrl.setText(url);
        qrPanel.setVisibility(View.VISIBLE);
    }

    private void stopQrServer() {
        if (qrServer != null) {
            qrServer.stop();
            qrServer = null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopQrServer();
        NetShare.stopSmbProxy();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN) {
            return super.onKeyDown(keyCode, event);
        }
        // 表单下按 MENU 呼出屏幕字符键盘，辅助无输入法电视输入
        if (mode == MODE_FORM && keyCode == KeyEvent.KEYCODE_MENU) {
            final TextView target = etPath.hasFocus() ? etPath
                    : (etUser.hasFocus() ? etUser : etPass);
            showSoftKey(target);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (mode == MODE_MENU) {
                finish();
            } else {
                showMenu();
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void showSoftKey(final TextView target) {
        SoftKeyDialog dlg = new SoftKeyDialog(this, getString(R.string.net_softkey_title),
                target.getText().toString(), new SoftKeyDialog.Callback() {
            @Override
            public void onInput(String text) {
                target.setText(text);
            }

            @Override
            public void onDelete() {
                String s = target.getText().toString();
                target.setText(s.length() > 0 ? s.substring(0, s.length() - 1) : "");
            }

            @Override
            public void onClear() {
                target.setText("");
            }
        });
        dlg.show();
    }

    private class MenuAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public NetShare.Item getItem(int position) {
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
                view = LayoutInflater.from(NetShareActivity.this)
                        .inflate(R.layout.item_music, parent, false);
            }
            NetShare.Item it = items.get(position);
            TextView title = (TextView) view.findViewById(R.id.tvItemTitle);
            TextView sub = (TextView) view.findViewById(R.id.tvItemSub);
            title.setText(it.title);
            if (mode == MODE_MENU) {
                sub.setText("");
            } else if (it.isDir) {
                sub.setText("目录");
            } else {
                sub.setText(it.size > 0
                        ? (it.size / 1024 / 1024) + " MB　·　" + it.url
                        : it.url);
            }
            return view;
        }
    }
}

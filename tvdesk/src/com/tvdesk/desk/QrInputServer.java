package com.tvdesk.desk;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.widget.ImageView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;

/**
 * 扫码输入：电视起一个局域网 HTTP 服务并生成二维码，
 * 手机扫码后在网页里填写 SMB 地址 / 用户名 / 密码，提交后回传电视自动填入表单。
 * 不依赖摄像头、不依赖外网，电视与手机在同一 WiFi 即可。
 */
public class QrInputServer {

    public interface ResultCallback {
        void onReceived(String path, String user, String pass);
    }

    private ServerSocket server;
    private volatile boolean running;
    private final ResultCallback callback;
    private boolean hidePath;

    public QrInputServer(ResultCallback cb) {
        this(cb, false);
    }

    /** hidePath=true 时手机端不显示「共享地址」输入框（地址已由扫描结果确定） */
    public QrInputServer(ResultCallback cb, boolean hidePath) {
        this.callback = cb;
        this.hidePath = hidePath;
    }

    /** 获取本机局域网 IP（优先 WiFi，其次枚举网卡） */
    private static String localIp(Context ctx) {
        try {
            WifiManager wm = (WifiManager) ctx.getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                WifiInfo info = wm.getConnectionInfo();
                if (info != null) {
                    int ip = info.getIpAddress();
                    if (ip != 0) {
                        return String.format("%d.%d.%d.%d",
                                ip & 0xFF, (ip >> 8) & 0xFF, (ip >> 16) & 0xFF, (ip >> 24) & 0xFF);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            Enumeration<NetworkInterface> nis = NetworkInterface.getNetworkInterfaces();
            while (nis != null && nis.hasMoreElements()) {
                NetworkInterface ni = nis.nextElement();
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs != null && addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (!a.isLoopbackAddress() && a.getHostAddress().indexOf(':') < 0) {
                        return a.getHostAddress();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return "127.0.0.1";
    }

    /** 启动服务并返回手机应扫码访问的 URL */
    public String start(Context ctx) {
        try {
            server = new ServerSocket(0, 8, InetAddress.getByName("0.0.0.0"));
            final int port = server.getLocalPort();
            running = true;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    while (running) {
                        try {
                            final Socket client = server.accept();
                            new Thread(new Runnable() {
                                @Override
                                public void run() {
                                    handle(client);
                                }
                            }).start();
                        } catch (Throwable t) {
                            break;
                        }
                    }
                }
            }, "qr-input").start();
            return "http://" + localIp(ctx) + ":" + port + "/";
        } catch (Throwable t) {
            return null;
        }
    }

    public void stop() {
        running = false;
        if (server != null) {
            try {
                server.close();
            } catch (Throwable ignored) {
            }
            server = null;
        }
    }

    private void handle(Socket client) {
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(client.getInputStream()));
            String line = br.readLine();
            if (line == null) {
                client.close();
                return;
            }
            String method = line.split(" ")[0];
            int contentLength = 0;
            String h;
            while ((h = br.readLine()) != null && h.length() > 0) {
                if (h.toLowerCase().startsWith("content-length:")) {
                    contentLength = Integer.parseInt(h.substring(15).trim());
                }
            }
            String body = "";
            if (contentLength > 0) {
                char[] buf = new char[contentLength];
                int read = 0;
                while (read < contentLength) {
                    int n = br.read(buf, read, contentLength - read);
                    if (n < 0) {
                        break;
                    }
                    read += n;
                }
                body = new String(buf, 0, read);
            }
            String response;
            if ("POST".equals(method)) {
                Map<String, String> form = parseForm(body);
                final String path = form.get("path") == null ? "" : form.get("path");
                final String user = form.get("user") == null ? "" : form.get("user");
                final String pass = form.get("pass") == null ? "" : form.get("pass");
                if (callback != null) {
                    callback.onReceived(path, user, pass);
                }
                response = page(true, hidePath);
            } else {
                response = page(false, hidePath);
            }
            OutputStream os = client.getOutputStream();
            String header = "HTTP/1.1 200 OK\r\n"
                    + "Content-Type: text/html; charset=utf-8\r\n"
                    + "Content-Length: " + response.getBytes("UTF-8").length + "\r\n"
                    + "Connection: close\r\n\r\n";
            os.write(header.getBytes("ASCII"));
            os.write(response.getBytes("UTF-8"));
            os.flush();
        } catch (Throwable ignored) {
        } finally {
            try {
                client.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static Map<String, String> parseForm(String body) {
        Map<String, String> out = new HashMap<String, String>();
        if (body == null || body.length() == 0) {
            return out;
        }
        String[] pairs = body.split("&");
        for (String p : pairs) {
            int i = p.indexOf('=');
            if (i > 0) {
                try {
                    out.put(URLDecoder.decode(p.substring(0, i), "UTF-8"),
                            URLDecoder.decode(p.substring(i + 1), "UTF-8"));
                } catch (Throwable ignored) {
                }
            }
        }
        return out;
    }

    private static String page(boolean submitted, boolean hidePath) {
        String tip = submitted ? "<p style='color:#2ecc71;font-weight:bold'>已发送到电视，请查看电视屏幕</p>" : "";
        String pathBlock = hidePath ? ""
                : "<label style='display:block;margin-top:14px'>共享地址</label>"
                + "<input name='path' placeholder='192.168.1.100/share' style='width:100%;padding:12px;font-size:16px;box-sizing:border-box;background:#1b2437;color:#fff;border:1px solid #33425e;border-radius:8px'>";
        return "<!doctype html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<title>TVDesk 扫码输入</title></head>"
                + "<body style='font-family:sans-serif;background:#0f1522;color:#e3eaf6;padding:24px;max-width:480px;margin:auto'>"
                + "<h2 style='color:#5a93ff'>TVDesk 网络共享</h2>"
                + "<p style='color:#8b99af'>" + (hidePath
                        ? "服务器地址已由扫描结果确定，只需填写账号密码，提交后自动填入电视"
                        : "在手机填写 SMB 共享信息，提交后自动填入电视") + "</p>"
                + tip
                + "<form method='post' action='/'>"
                + pathBlock
                + "<label style='display:block;margin-top:14px'>用户名（可选）</label>"
                + "<input name='user' style='width:100%;padding:12px;font-size:16px;box-sizing:border-box;background:#1b2437;color:#fff;border:1px solid #33425e;border-radius:8px'>"
                + "<label style='display:block;margin-top:14px'>密码（可选）</label>"
                + "<input name='pass' type='password' style='width:100%;padding:12px;font-size:16px;box-sizing:border-box;background:#1b2437;color:#fff;border:1px solid #33425e;border-radius:8px'>"
                + "<button type='submit' style='margin-top:20px;width:100%;padding:14px;font-size:17px;background:#2e5a9e;color:#fff;border:none;border-radius:8px'>发送到电视</button>"
                + "</form></body></html>";
    }

    /** 生成二维码 Bitmap 显示到 ImageView */
    public static Bitmap qrBitmap(String text, int size) {
        try {
            Map<EncodeHintType, Object> hints = new HashMap<EncodeHintType, Object>();
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.MARGIN, 1);
            BitMatrix matrix = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints);
            int[] pixels = new int[size * size];
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    pixels[y * size + x] = matrix.get(x, y) ? 0xFF000000 : 0xFFFFFFFF;
                }
            }
            return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888);
        } catch (WriterException e) {
            return null;
        }
    }
}

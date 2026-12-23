package com.tvdesk.desk;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * 自动更新：查询 GitHub Releases 最新版本，按当前机型挑选对应 APK，下载并调起安装。
 * 机型判断：
 *  - Android 4.3 (API 18) → 选 -4.3 包
 *  - 否则若当前是 TCL 专用包（无 HOME 声明）→ 选 -tcl 包
 *  - 否则 → 选通用包
 */
public final class UpdateChecker {

    private static final String GITHUB_API = "https://api.github.com";
    private static final String API_PATH = "/repos/junjie-888/TVDesk/releases/latest";
    /** GitHub 加速镜像（前缀直接拼在原 GitHub URL 前），多源回退：加速优先，直连兜底 */
    private static final String[] MIRRORS = {
            "https://gh-proxy.com/"
    };
    private static final int TIMEOUT = 12000;

    /** 生成 API 候选地址：加速镜像优先，最后直连 */
    private static String[] apiUrls() {
        String[] out = new String[MIRRORS.length + 1];
        for (int i = 0; i < MIRRORS.length; i++) {
            out[i] = MIRRORS[i] + GITHUB_API + API_PATH;
        }
        out[MIRRORS.length] = GITHUB_API + API_PATH;
        return out;
    }

    /** 生成下载候选地址：加速镜像优先，最后直连 */
    private static String[] downloadUrls(String original) {
        String[] out = new String[MIRRORS.length + 1];
        for (int i = 0; i < MIRRORS.length; i++) {
            out[i] = MIRRORS[i] + original;
        }
        out[MIRRORS.length] = original;
        return out;
    }

    public static final class Result {
        public String version;
        public String downloadUrl;
        public String fileName;
        public String body;
        public boolean newer;
    }

    private UpdateChecker() {
    }

    /**
     * Android 4.3 默认不启用 TLS 1.2，而 GitHub 只接受 TLS 1.2+，
     * 这里包一层 SocketFactory 强制开启 TLS 1.2（以及可用的 AEAD 套件）。
     */
    private static final class Tls12SocketFactory extends javax.net.ssl.SSLSocketFactory {
        private final javax.net.ssl.SSLSocketFactory delegate;

        Tls12SocketFactory(javax.net.ssl.SSLSocketFactory d) {
            this.delegate = d;
        }

        private javax.net.ssl.SSLSocket enable(javax.net.ssl.SSLSocket s) {
            return enable(s, null);
        }

        /** Android 4.3 的 HttpsURLConnection 不会自动发送 SNI，GitHub 需要 SNI 才能选出正确证书 */
        private javax.net.ssl.SSLSocket enable(javax.net.ssl.SSLSocket s, String host) {
            if (s == null) {
                return null;
            }
            if (host != null && host.length() > 0) {
                try {
                    java.lang.reflect.Method m = s.getClass().getMethod("setHostname", String.class);
                    m.invoke(s, host);
                } catch (Throwable ignored) {
                }
            }
            try {
                java.util.List<String> supportedProtos = java.util.Arrays.asList(s.getSupportedProtocols());
                java.util.List<String> protos = new java.util.ArrayList<String>();
                for (String p : new String[]{"TLSv1.2", "TLSv1.1", "TLSv1"}) {
                    if (supportedProtos.contains(p)) {
                        protos.add(p);
                    }
                }
                if (!protos.isEmpty()) {
                    s.setEnabledProtocols(protos.toArray(new String[protos.size()]));
                }
            } catch (Throwable ignored) {
            }
            // 保留设备支持的所有套件，避免人工白名单排除掉服务端要求的套件
            return s;
        }

        @Override
        public String[] getDefaultCipherSuites() {
            return delegate.getDefaultCipherSuites();
        }

        @Override
        public String[] getSupportedCipherSuites() {
            return delegate.getSupportedCipherSuites();
        }

        @Override
        public java.net.Socket createSocket() throws java.io.IOException {
            return enable((javax.net.ssl.SSLSocket) delegate.createSocket());
        }

        @Override
        public java.net.Socket createSocket(java.net.Socket s, String host, int port, boolean autoClose)
                throws java.io.IOException {
            return enable((javax.net.ssl.SSLSocket) delegate.createSocket(s, host, port, autoClose), host);
        }

        @Override
        public java.net.Socket createSocket(String host, int port)
                throws java.io.IOException {
            return enable((javax.net.ssl.SSLSocket) delegate.createSocket(host, port), host);
        }

        @Override
        public java.net.Socket createSocket(String host, int port, java.net.InetAddress localHost,
                                            int localPort) throws java.io.IOException {
            return enable((javax.net.ssl.SSLSocket) delegate.createSocket(host, port, localHost, localPort), host);
        }

        @Override
        public java.net.Socket createSocket(java.net.InetAddress host, int port)
                throws java.io.IOException {
            return enable((javax.net.ssl.SSLSocket) delegate.createSocket(host, port), host.getHostName());
        }

        @Override
        public java.net.Socket createSocket(java.net.InetAddress address, int port,
                                            java.net.InetAddress localAddress, int localPort)
                throws java.io.IOException {
            return enable((javax.net.ssl.SSLSocket) delegate.createSocket(address, port, localAddress, localPort),
                    address.getHostName());
        }
    }

    /** 打开 HTTPS 连接：Android 4.3 走 TLS 1.2 兼容工厂 */
    private static HttpURLConnection open(String url, int connectTimeout, int readTimeout)
            throws java.io.IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(connectTimeout);
        c.setReadTimeout(readTimeout);
        c.setRequestProperty("User-Agent", "TVDesk-Update");
        if (c instanceof javax.net.ssl.HttpsURLConnection && Build.VERSION.SDK_INT < 20) {
            try {
                // Android 4.3 必须用 TLSv1.2 的 SSLContext 才能拿到 GCM 等现代套件
                javax.net.ssl.SSLContext sc = javax.net.ssl.SSLContext.getInstance("TLSv1.2");
                sc.init(null, null, null);
                ((javax.net.ssl.HttpsURLConnection) c).setSSLSocketFactory(
                        new Tls12SocketFactory(sc.getSocketFactory()));
            } catch (Throwable ignored) {
            }
        }
        return c;
    }

    /** 当前应用是否已声明 HOME（TCL 专用包不声明） */
    private static boolean currentHasHome(Context ctx) {
        try {
            android.content.pm.PackageManager pm = ctx.getPackageManager();
            android.content.Intent home = new android.content.Intent(android.content.Intent.ACTION_MAIN);
            home.addCategory(android.content.Intent.CATEGORY_HOME);
            home.setPackage(ctx.getPackageName());
            return !pm.queryIntentActivities(home, 0).isEmpty();
        } catch (Throwable t) {
            return true;
        }
    }

    public static String currentVersion(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return pi.versionName == null ? "" : pi.versionName;
        } catch (Throwable t) {
            return "";
        }
    }

    private static int compareVersion(String a, String b) {
        int[] va = nums(a);
        int[] vb = nums(b);
        int n = Math.max(va.length, vb.length);
        for (int i = 0; i < n; i++) {
            int x = i < va.length ? va[i] : 0;
            int y = i < vb.length ? vb[i] : 0;
            if (x != y) {
                return x > y ? 1 : -1;
            }
        }
        return 0;
    }

    private static int[] nums(String v) {
        String[] parts = v.replaceAll("[^0-9.]", "").split("\\.");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                out[i] = Integer.parseInt(parts[i]);
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    /** 读取网络文本：Android 4.3 走系统 wget，5.0+ 走 Java HTTPS */
    private static String httpGet(Context ctx, String url) throws java.io.IOException {
        if (Build.VERSION.SDK_INT < 20) {
            return wgetText(url);
        }
        HttpURLConnection c = open(url, TIMEOUT, TIMEOUT);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        InputStream in = c.getInputStream();
        StringBuilder sb = new StringBuilder();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) {
            sb.append(new String(buf, 0, n, "UTF-8"));
        }
        in.close();
        return sb.toString();
    }

    /** Android 4.3 的 Java SSL 栈无法与 GitHub 握手，借系统 wget（同样基于 OpenSSL）取回内容 */
    private static String wgetText(String url) throws java.io.IOException {
        Process p = new ProcessBuilder("wget", "--no-check-certificate", "-q",
                "-O", "-", "-T", "15", url).start();
        InputStream in = p.getInputStream();
        StringBuilder sb = new StringBuilder();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) {
            sb.append(new String(buf, 0, n, "UTF-8"));
        }
        in.close();
        try {
            int rc = p.waitFor();
            if (rc != 0 || sb.length() == 0) {
                throw new java.io.IOException("wget rc=" + rc);
            }
        } catch (InterruptedException e) {
            throw new java.io.IOException("wget interrupted");
        }
        return sb.toString();
    }

    /** 下载 APK 到文件：Android 4.3 走系统 wget */
    private static boolean wgetFile(String url, File out) {
        try {
            Process p = new ProcessBuilder("wget", "--no-check-certificate", "-q",
                    "-O", out.getAbsolutePath(), "-T", "40", url).start();
            p.getInputStream().close();
            int rc = p.waitFor();
            return rc == 0 && out.exists() && out.length() > 100000;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 校验下载 APK 的签名与当前已安装应用一致，防止 wget 跳过证书校验带来的中间人风险 */
    private static boolean sameSignature(Context ctx, File apk) {
        try {
            android.content.pm.PackageManager pm = ctx.getPackageManager();
            PackageInfo cur = pm.getPackageInfo(ctx.getPackageName(),
                    android.content.pm.PackageManager.GET_SIGNATURES);
            PackageInfo dl = pm.getPackageArchiveInfo(apk.getAbsolutePath(),
                    android.content.pm.PackageManager.GET_SIGNATURES);
            if (cur == null || dl == null || cur.signatures == null || dl.signatures == null
                    || cur.signatures.length == 0 || dl.signatures.length == 0) {
                return false;
            }
            return java.util.Arrays.equals(cur.signatures[0].toByteArray(),
                    dl.signatures[0].toByteArray());
        } catch (Throwable t) {
            return false;
        }
    }

    /** 请求最新版本信息（在后台线程调用），多源回退：加速镜像优先，直连兜底 */
    public static Result check(Context ctx) {
        String[] urls = apiUrls();
        for (int u = 0; u < urls.length; u++) {
            Result r = checkOne(ctx, urls[u]);
            if (r != null) {
                return r;
            }
        }
        return null;
    }

    private static Result checkOne(Context ctx, String apiUrl) {
        try {
            String text = httpGet(ctx, apiUrl);
            JSONObject json = new JSONObject(text);
            String tag = json.optString("tag_name", "");
            String version = tag.startsWith("v") ? tag.substring(1) : tag;
            JSONArray assets = json.optJSONArray("assets");
            if (assets == null) {
                return null;
            }
            android.util.Log.d("TVDeskUpdate", "check ok via " + apiUrl + " version=" + version);

            boolean is43 = Build.VERSION.SDK_INT <= 18;
            boolean isTcl = !currentHasHome(ctx);
            String suffix = is43 ? (isTcl ? "-4.3-tcl.apk" : "-4.3.apk")
                    : (isTcl ? "-tcl.apk" : ".apk");
            String want = "TVDesk-v" + version + suffix;

            String fallback = null;
            for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.getJSONObject(i);
                String name = a.optString("name", "");
                String url = a.optString("browser_download_url", "");
                if (name.equals(want)) {
                    Result r = new Result();
                    r.version = version;
                    r.fileName = name;
                    r.downloadUrl = url;
                    r.body = json.optString("body", "");
                    r.newer = compareVersion(version, currentVersion(ctx)) > 0;
                    return r;
                }
                if (name.startsWith("TVDesk-v") && name.endsWith(suffix) && fallback == null) {
                    fallback = name + "|" + url;
                }
            }
            if (fallback != null) {
                String[] p = fallback.split("\\|", 2);
                Result r = new Result();
                r.version = version;
                r.fileName = p[0];
                r.downloadUrl = p[1];
                r.body = json.optString("body", "");
                r.newer = compareVersion(version, currentVersion(ctx)) > 0;
                return r;
            }
            return null;
        } catch (Throwable t) {
            android.util.Log.e("TVDeskUpdate", "check failed: " + apiUrl, t);
            return null;
        }
    }

    /** 下载 APK 到公共下载目录，返回本地文件（后台线程调用），多源回退 + 签名校验 */
    public static File download(Context ctx, String url, String fileName) {
        File dir = ctx.getExternalFilesDir(null);
        if (dir == null) {
            dir = Environment.getExternalStorageDirectory();
        }
        File out = new File(dir, fileName);
        String[] urls = downloadUrls(url);
        for (int i = 0; i < urls.length; i++) {
            boolean ok;
            if (Build.VERSION.SDK_INT < 20) {
                ok = wgetFile(urls[i], out);
            } else {
                ok = javaDownload(urls[i], out);
            }
            if (ok && sameSignature(ctx, out)) {
                return out;
            }
            android.util.Log.e("TVDeskUpdate", "download failed: " + urls[i]);
        }
        if (out.exists()) {
            out.delete();
        }
        return null;
    }

    private static boolean javaDownload(String url, File out) {
        try {
            HttpURLConnection c = open(url, TIMEOUT, 30000);
            InputStream in = c.getInputStream();
            FileOutputStream fos = new FileOutputStream(out, false);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                fos.write(buf, 0, n);
            }
            fos.close();
            in.close();
            return out.exists() && out.length() > 100000;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 调起系统安装器（targetSdk 19，各版本均可直接 file:// 安装） */
    public static void install(Context ctx, File apk) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(Uri.fromFile(apk), "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(intent);
        } catch (Throwable ignored) {
        }
    }
}

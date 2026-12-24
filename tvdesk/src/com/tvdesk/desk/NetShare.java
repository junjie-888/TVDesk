package com.tvdesk.desk;

import android.content.Context;
import android.net.DhcpInfo;
import android.net.wifi.WifiManager;

import tvdesk.jcifs.CIFSContext;
import tvdesk.jcifs.config.PropertyConfiguration;
import tvdesk.jcifs.context.BaseContext;
import tvdesk.jcifs.smb.NtlmPasswordAuthentication;
import tvdesk.jcifs.smb.SmbFile;
import tvdesk.jcifs.smb.SmbFileInputStream;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 局域网视频共享：
 *  1) SMB/CIFS：手动地址 + 用户名密码，列出共享目录（jcifs，SMB1/NTLM）
 *  2) DLNA/UPnP：SSDP 组播自动发现媒体服务器，SOAP Browse 列出视频
 *  3) SMB 视频流代理：把 smb:// 转成 http://127.0.0.1 供 VideoView 播放（支持 Range）
 */
public final class NetShare {

    private static final String[] VIDEO_EXTS = {
            ".mp4", ".mkv", ".avi", ".mov", ".rmvb", ".rm", ".flv",
            ".wmv", ".ts", ".m2ts", ".3gp", ".webm", ".m4v", ".vob", ".mpg", ".mpeg"
    };

    private NetShare() {
    }

    public static final class Item {
        public String title;
        public String url;       // smb://... 或 http://...
        public String auth;      // SMB 认证信息（domain;user;pass 的加密串或明文，仅内存用）
        public String[] shareNames; // 同一服务器枚举到的多个共享名（用于选择）
        public String[] shareUrls;  // 与 shareNames 对应的共享 URL
        public boolean isDir;
        public long size;
        public boolean isNetwork;

        public Item(String title, String url, boolean isDir, long size, boolean isNetwork) {
            this.title = title;
            this.url = url;
            this.isDir = isDir;
            this.size = size;
            this.isNetwork = isNetwork;
        }
    }

    public static boolean isVideo(String name) {
        if (name == null) {
            return false;
        }
        String lower = name.toLowerCase(Locale.US);
        for (String e : VIDEO_EXTS) {
            if (lower.endsWith(e)) {
                return true;
            }
        }
        return false;
    }

    // ===================== SMB =====================

    /** 规整用户输入的 SMB 地址：支持 192.168.1.10、\\192.168.1.10\share、smb://... */
    public static String normalizeSmbPath(String input) {
        if (input == null) {
            return "";
        }
        String s = input.trim().replace('\\', '/');
        if (s.startsWith("smb://")) {
            s = s.substring(6);
        } else if (s.startsWith("smb:/")) {
            s = s.substring(5);
        }
        // 只压缩路径部分的重复斜杠，保留 smb:// 协议头的双斜杠
        while (s.contains("//")) {
            s = s.replace("//", "/");
        }
        s = "smb://" + s;
        if (!s.endsWith("/")) {
            s += "/";
        }
        return s;
    }

    /** jcifs-ng 基础上下文：开启 SMB2/3，保留 SMB1 兼容，缩短超时（静态缓存复用连接池） */
    private static CIFSContext baseContext() {
        return BaseHolder.CTX;
    }

    private static final class BaseHolder {
        static final CIFSContext CTX = create();
        static CIFSContext create() {
            Properties p = new Properties();
            p.setProperty("jcifs.smb.client.enableSMB2", "true");
            p.setProperty("jcifs.smb.client.disableSMB1", "false");
            p.setProperty("jcifs.smb.client.connTimeout", "6000");
            p.setProperty("jcifs.smb.client.responseTimeout", "8000");
            p.setProperty("jcifs.smb.client.soTimeout", "12000");
            p.setProperty("jcifs.smb.client.useExtendedSecurity", "true");
            try {
                return new BaseContext(new PropertyConfiguration(p));
            } catch (Throwable t) {
                try {
                    return new BaseContext(new PropertyConfiguration(new Properties()));
                } catch (Throwable ignored) {
                    return null;
                }
            }
        }
    }

    /** 根据用户名/密码构造带凭据的 CIFSContext（匿名返回 withAnonymousCredentials） */
    private static CIFSContext auth(String user, String pass) {
        CIFSContext base = baseContext();
        String u = user == null ? "" : user.trim();
        String p = pass == null ? "" : pass;
        if (u.length() == 0) {
            return base.withAnonymousCredentials();
        }
        String domain = "";
        int slash = u.indexOf('\\');
        if (slash >= 0) {
            domain = u.substring(0, slash);
            u = u.substring(slash + 1);
        }
        NtlmPasswordAuthentication ntlm =
                new NtlmPasswordAuthentication(base, domain, u, p);
        return base.withCredentials(ntlm);
    }

    /** 列出 SMB 目录（含子目录与视频文件），支持 SMB2/3 */
    public static List<Item> listSmb(String path, String user, String pass) throws Exception {
        String url = normalizeSmbPath(path);
        CIFSContext ctx = auth(user, pass);
        SmbFile dir = new SmbFile(url, ctx);
        SmbFile[] files = dir.listFiles();
        List<Item> out = new ArrayList<Item>();
        if (files == null) {
            return out;
        }
        for (SmbFile f : files) {
            String name = f.getName();
            if (name == null || name.startsWith(".") || name.equals("IPC$")) {
                continue;
            }
            boolean isDir = f.isDirectory();
            if (!isDir && !isVideo(name)) {
                continue;
            }
            long size = 0;
            try {
                if (!isDir) {
                    size = f.length();
                }
            } catch (Throwable ignored) {
            }
            Item it = new Item(isDir ? name + "/" : name, f.getPath(), isDir, size, true);
            it.auth = user + "\n" + pass;
            out.add(it);
        }
        sort(out);
        return out;
    }

    // ===================== 局域网文件共享服务扫描 =====================

    /** 获取本机局域网 IPv4（优先 WiFi，其次枚举网卡） */
    public static String localIp(Context ctx) {
        try {
            WifiManager wm = (WifiManager) ctx.getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                DhcpInfo di = wm.getDhcpInfo();
                if (di != null && di.ipAddress != 0) {
                    int ip = di.ipAddress;
                    return String.format(Locale.US, "%d.%d.%d.%d",
                            ip & 0xFF, (ip >> 8) & 0xFF, (ip >> 16) & 0xFF, (ip >> 24) & 0xFF);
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
        return "";
    }

    /** 由本机 IP 推 /24 网段前缀，如 "192.168.11." */
    private static String subnetPrefix(String ip) {
        if (ip == null) {
            return "";
        }
        int last = ip.lastIndexOf('.');
        return last > 0 ? ip.substring(0, last + 1) : "";
    }

    /** 探测某个 IP 是否开放 SMB 端口（445 优先，其次 139） */
    private static boolean hasSmbPort(String ip, int timeoutMs) {
        int[] ports = {445, 139};
        for (int port : ports) {
            Socket s = new Socket();
            try {
                s.connect(new InetSocketAddress(ip, port), timeoutMs);
                return true;
            } catch (Throwable ignored) {
            } finally {
                try {
                    s.close();
                } catch (Throwable ignored) {
                }
            }
        }
        return false;
    }

    /**
     * 扫描同一 /24 网段内开放 SMB 文件共享服务的主机，并列出每台主机的共享目录。
     * 返回项分两类：
     *  - isDir=true 的共享目录（smb://ip/share/），点击可直接进入浏览视频
     *  - url 以 "host:" 开头的主机（端口开放但列共享失败，多半需要用户名/密码或服务端禁用了 SMB1），
     *    点击后引导用户输入凭据
     */
    public static List<Item> scanLanShares(Context ctx, String user, String pass, int timeoutMs) {
        List<Item> out = new ArrayList<Item>();
        String prefix = subnetPrefix(localIp(ctx));
        if (prefix.length() == 0) {
            return out;
        }

        // 1) 并发探测 1..254 的 SMB 端口
        ExecutorService pool = Executors.newFixedThreadPool(32);
        List<Future<String>> futures = new ArrayList<Future<String>>();
        final int to = timeoutMs;
        for (int i = 1; i <= 254; i++) {
            final String ip = prefix + i;
            futures.add(pool.submit(new Callable<String>() {
                @Override
                public String call() {
                    return hasSmbPort(ip, to) ? ip : null;
                }
            }));
        }
        List<String> hosts = new ArrayList<String>();
        for (Future<String> f : futures) {
            try {
                String ip = f.get();
                if (ip != null) {
                    hosts.add(ip);
                }
            } catch (Throwable ignored) {
            }
        }
        pool.shutdownNow();

        // 2) 逐台尝试枚举共享目录：先用户凭据，失败再匿名；每台服务器只保留一条
        Set<String> seenIps = new HashSet<String>();
        for (String ip : hosts) {
            if (!seenIps.add(ip)) {
                continue;
            }
            String root = "smb://" + ip + "/";
            List<Item> shares = null;
            try {
                shares = listSmb(root, user, pass);
            } catch (Throwable ignored) {
            }
            if (shares == null || shares.isEmpty()) {
                try {
                    shares = listSmb(root, "", "");
                } catch (Throwable ignored) {
                }
            }
            // 过滤系统/打印/管理共享，合并为「该服务器下的共享名」展示
            List<String> names = new ArrayList<String>();
            List<String> urls = new ArrayList<String>();
            if (shares != null) {
                for (Item s : shares) {
                    if (!s.isDir) {
                        continue;
                    }
                    String nm = s.title == null ? "" : s.title.replace("/", "");
                    if (nm.endsWith("$") || nm.equalsIgnoreCase("print")
                            || nm.equalsIgnoreCase("shared prints")) {
                        continue;
                    }
                    names.add(nm);
                    urls.add(s.url);
                }
            }
            if (!names.isEmpty()) {
                StringBuilder sb = new StringBuilder(ip);
                sb.append(" / ");
                for (int k = 0; k < names.size() && k < 3; k++) {
                    if (k > 0) {
                        sb.append("、");
                    }
                    sb.append(names.get(k));
                }
                if (names.size() > 3) {
                    sb.append(" 等 ").append(names.size()).append(" 个共享");
                }
                Item it = new Item(sb.toString(), urls.get(0), true, 0, true);
                it.auth = (user == null ? "" : user) + "\n" + (pass == null ? "" : pass);
                it.shareNames = names.toArray(new String[0]);
                it.shareUrls = urls.toArray(new String[0]);
                out.add(it);
            } else {
                // 端口开放但没列出共享 → 主机条目，点击进入填写账号（地址已确定）
                out.add(new Item(ip + "（SMB 共享，点击填写账号）",
                        "host:" + ip, true, 0, true));
            }
        }

        // 3) 补充 SSDP 发现的 DLNA / UPnP 媒体服务器（按 IP 去重，避免与 SMB 主机重复）
        List<String> dlna = discoverMediaServers(ctx, Math.min(timeoutMs, 2500));
        for (String loc : dlna) {
            try {
                String h = new URL(loc).getHost();
                if (h != null && h.length() > 0 && seenIps.add(h)) {
                    out.add(new Item("DLNA 媒体服务器 " + h,
                            "dlna:" + loc, true, 0, true));
                }
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    /** 把 jcifs / 网络异常转成用户能看懂的中文原因 */
    public static String describeFailure(Throwable t) {
        String msg = t == null ? "" : (t.getMessage() == null ? "" : t.getMessage());
        String low = msg.toLowerCase(Locale.US);
        if (low.contains("logon failure") || low.contains("access denied")
                || low.contains("account is not") || low.contains("bad password")
                || low.contains("invalid credentials")) {
            return "用户名或密码错误；若共享端是 Windows，请确认已开启「文件和打印机共享」并使用系统账号密码";
        }
        if (low.contains("network name cannot be found") || low.contains("not enough resources")
                || low.contains("operation failed: 0xc0000135")) {
            return "共享名不存在，请检查地址中的共享名是否正确（如 192.168.1.100/影片）";
        }
        if (low.contains("smb1") || low.contains("smb2") || low.contains("dialect")
                || low.contains("protocol")) {
            return "协议协商失败：请确认共享端开启了 SMB2/SMB3 文件共享";
        }
        if (low.contains("connection refused") || low.contains("failed to connect to server")
                || low.contains("network is unreachable") || low.contains("no route to host")) {
            return "连不上共享主机：确认同 WiFi、共享端已开机并开启文件共享、路由器未开启 AP/无线隔离";
        }
        if (low.contains("timeout") || low.contains("timed out")) {
            return "连接超时：确认同 WiFi、IP 正确、共享端防火墙放行 445/139 端口";
        }
        if (low.contains("unknown host") || low.contains("not found")) {
            return "找不到主机：请直接输入 IP（如 192.168.1.100/share），避免用主机名";
        }
        return msg.length() > 0 ? msg : "连接失败，请检查地址/账号/共享权限";
    }

    // ===================== DLNA / UPnP =====================

    /** SSDP 发现同网段 UPnP 媒体服务器，返回设备描述 URL */
    public static List<String> discoverMediaServers(int timeoutMs) {
        return discoverMediaServers(null, timeoutMs);
    }

    /** 带 MulticastLock 的 SSDP 发现（Android 接收组播响应需持锁） */
    public static List<String> discoverMediaServers(Context ctx, int timeoutMs) {
        List<String> locations = new ArrayList<String>();
        Set<String> seen = new HashSet<String>();
        WifiManager.MulticastLock lock = null;
        if (ctx != null) {
            try {
                WifiManager wm = (WifiManager) ctx.getSystemService(Context.WIFI_SERVICE);
                if (wm != null) {
                    lock = wm.createMulticastLock("tvdesk-ssdp");
                    lock.setReferenceCounted(false);
                    lock.acquire();
                }
            } catch (Throwable ignored) {
            }
        }
        DatagramSocket sock = null;
        try {
            sock = new DatagramSocket();
            sock.setSoTimeout(1200);
            InetAddress mcast = InetAddress.getByName("239.255.255.250");
            String req = "M-SEARCH * HTTP/1.1\r\n"
                    + "HOST: 239.255.255.250:1900\r\n"
                    + "MAN: \"ssdp:discover\"\r\n"
                    + "MX: 2\r\n"
                    + "ST: urn:schemas-upnp-org:device:MediaServer:1\r\n\r\n";
            byte[] reqBytes = req.getBytes("UTF-8");
            DatagramPacket send = new DatagramPacket(reqBytes, reqBytes.length, mcast, 1900);
            sock.send(send);

            long deadline = System.currentTimeMillis() + timeoutMs;
            while (System.currentTimeMillis() < deadline) {
                byte[] buf = new byte[4096];
                DatagramPacket recv = new DatagramPacket(buf, buf.length);
                try {
                    sock.receive(recv);
                } catch (java.net.SocketTimeoutException to) {
                    continue;
                }
                String resp = new String(recv.getData(), 0, recv.getLength(), "UTF-8");
                String loc = header(resp, "LOCATION");
                if (loc != null && loc.length() > 0 && seen.add(loc)) {
                    locations.add(loc);
                }
                String st = header(resp, "ST");
                if (st != null && st.toLowerCase(Locale.US).contains("contentdirectory")) {
                    // 有些设备直接回报 service，其 USN 里含设备描述地址，这里简化处理
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (sock != null) {
                sock.close();
            }
            if (lock != null) {
                try {
                    lock.release();
                } catch (Throwable ignored) {
                }
            }
        }
        return locations;
    }

    /** 从设备描述 XML 解析出 ContentDirectory 的 controlURL 与 serviceType */
    private static String[] contentDirectoryService(String descUrl) {
        try {
            String xml = httpGet(descUrl, 4000);
            if (xml == null) {
                return null;
            }
            Matcher m = Pattern.compile("<service>(.*?)</service>", Pattern.DOTALL).matcher(xml);
            while (m.find()) {
                String block = m.group(1);
                String type = xmlTag(block, "serviceType");
                String control = xmlTag(block, "controlURL");
                String scpd = xmlTag(block, "SCPDURL");
                if (type != null && type.toLowerCase(Locale.US).contains("contentdirectory")
                        && control != null && control.length() > 0) {
                    String base = descUrl.substring(0, descUrl.indexOf('/', descUrl.indexOf("://") + 3) >= 0
                            ? descUrl.indexOf('/', descUrl.indexOf("://") + 3) : descUrl.length());
                    String ctrlUrl = control.startsWith("http") ? control : base + control;
                    return new String[]{type, ctrlUrl};
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** 浏览所有已发现的 DLNA 媒体服务器，列出视频 */
    public static List<Item> browseDlna(int discoverMs) {
        List<Item> out = new ArrayList<Item>();
        List<String> locations = discoverMediaServers(discoverMs);
        for (String loc : locations) {
            String[] svc = contentDirectoryService(loc);
            if (svc == null) {
                continue;
            }
            try {
                out.addAll(browseContainer(svc[0], svc[1], "0"));
            } catch (Throwable ignored) {
            }
        }
        sort(out);
        return out;
    }

    /** 浏览单个 DLNA 媒体服务器（按其设备描述 URL） */
    public static List<Item> browseDlnaAt(String descUrl) {
        List<Item> out = new ArrayList<Item>();
        String[] svc = contentDirectoryService(descUrl);
        if (svc == null) {
            return out;
        }
        try {
            out.addAll(browseContainer(svc[0], svc[1], "0"));
        } catch (Throwable ignored) {
        }
        sort(out);
        return out;
    }

    private static List<Item> browseContainer(String serviceType, String controlUrl, String objectId) {
        List<Item> out = new ArrayList<Item>();
        String body = "<?xml version=\"1.0\" encoding=\"utf-8\"?>"
                + "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" "
                + "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">"
                + "<s:Body><u:Browse xmlns:u=\"" + serviceType + "\">"
                + "<ObjectID>" + objectId + "</ObjectID>"
                + "<BrowseFlag>BrowseDirectChildren</BrowseFlag>"
                + "<Filter>dc:title,res</Filter>"
                + "<StartingIndex>0</StartingIndex><RequestedCount>500</RequestedCount>"
                + "<SortCriteria></SortCriteria></u:Browse></s:Body></s:Envelope>";
        String resp = httpPost(controlUrl, body, "urn:schemas-upnp-org:service:ContentDirectory:1#Browse", 6000);
        if (resp == null) {
            return out;
        }
        Matcher m = Pattern.compile("<item([^>]*)>(.*?)</item>", Pattern.DOTALL).matcher(resp);
        while (m.find()) {
            String attrs = m.group(1);
            String inner = m.group(2);
            String title = xmlTag(inner, "dc:title");
            String res = xmlTag(inner, "res");
            if (res == null || res.length() == 0) {
                continue;
            }
            String protocol = attr(attrs, "protocolInfo");
            if (protocol != null && !protocol.toLowerCase(Locale.US).startsWith("http")) {
                continue; // 只收能直接 HTTP 播放的
            }
            if (title == null || title.length() == 0) {
                title = res.substring(res.lastIndexOf('/') + 1);
            }
            long size = 0;
            Matcher sz = Pattern.compile("size=(\\d+)").matcher(attrs + " " + res);
            if (sz.find()) {
                try {
                    size = Long.parseLong(sz.group(1));
                } catch (Throwable ignored) {
                }
            }
            out.add(new Item(title, res, false, size, true));
        }
        return out;
    }

    private static String httpGet(String url, int timeout) {
        try {
            URL u = new URL(url);
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) u.openConnection();
            c.setConnectTimeout(timeout);
            c.setReadTimeout(timeout);
            InputStream in = c.getInputStream();
            try {
                return readAll(in);
            } finally {
                in.close();
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private static String httpPost(String url, String body, String soapAction, int timeout) {
        try {
            URL u = new URL(url);
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) u.openConnection();
            c.setConnectTimeout(timeout);
            c.setReadTimeout(timeout);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"");
            c.setRequestProperty("SOAPAction", "\"" + soapAction + "\"");
            OutputStream os = c.getOutputStream();
            os.write(body.getBytes("UTF-8"));
            os.close();
            InputStream in = c.getInputStream();
            try {
                return readAll(in);
            } finally {
                in.close();
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) {
            bos.write(buf, 0, n);
        }
        return new String(bos.toByteArray(), "UTF-8");
    }

    private static String header(String raw, String name) {
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(
                    new java.io.ByteArrayInputStream(raw.getBytes("UTF-8"))));
            String line;
            while ((line = br.readLine()) != null) {
                int idx = line.indexOf(':');
                if (idx > 0 && line.substring(0, idx).trim().equalsIgnoreCase(name)) {
                    return line.substring(idx + 1).trim();
                }
            }
            return null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String xmlTag(String xml, String tag) {
        Matcher m = Pattern.compile("<" + Pattern.quote(tag) + "(?:\\s[^>]*)?>(.*?)</" + Pattern.quote(tag) + ">",
                Pattern.DOTALL).matcher(xml);
        if (m.find()) {
            String v = m.group(1).trim();
            try {
                return URLDecoder.decode(v, "UTF-8");
            } catch (Throwable ignored) {
                return v;
            }
        }
        return null;
    }

    private static String attr(String attrs, String name) {
        Matcher m = Pattern.compile(name + "=\"([^\"]*)\"").matcher(attrs);
        return m.find() ? m.group(1) : null;
    }

    private static void sort(List<Item> list) {
        java.util.Collections.sort(list, new java.util.Comparator<Item>() {
            @Override
            public int compare(Item a, Item b) {
                if (a.isDir != b.isDir) {
                    return a.isDir ? -1 : 1;
                }
                return a.title.compareToIgnoreCase(b.title);
            }
        });
    }

    // ===================== SMB 流代理 =====================

    private static ServerSocket proxyServer;
    private static volatile SmbFile currentSmbFile;
    private static volatile String currentAuth;
    private static volatile boolean proxyRunning;

    /** 为 smb:// 视频启动本地 HTTP 代理，返回可给 VideoView 播放的 http 地址 */
    public static String startSmbProxy(String smbUrl, String auth) {
        stopSmbProxy();
        try {
            CIFSContext ctx = parseAuth(auth);
            currentSmbFile = new SmbFile(smbUrl, ctx);
            currentAuth = auth;
            proxyRunning = true;
            proxyServer = new ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"));
            final int port = proxyServer.getLocalPort();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    while (proxyRunning) {
                        try {
                            final Socket client = proxyServer.accept();
                            new Thread(new Runnable() {
                                @Override
                                public void run() {
                                    serveSmb(client);
                                }
                            }).start();
                        } catch (Throwable t) {
                            break;
                        }
                    }
                }
            }, "smb-proxy").start();
            return "http://127.0.0.1:" + port + "/video";
        } catch (Throwable t) {
            return null;
        }
    }

    private static CIFSContext parseAuth(String auth) {
        if (auth == null || auth.length() == 0) {
            return baseContext().withAnonymousCredentials();
        }
        String[] parts = auth.split("\n", -1);
        if (parts.length < 2) {
            return baseContext().withAnonymousCredentials();
        }
        return auth(parts[0], parts[1]);
    }

    private static void serveSmb(Socket client) {
        SmbFileInputStream in = null;
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(client.getInputStream()));
            String req = br.readLine();
            if (req == null) {
                client.close();
                return;
            }
            // 读取完整请求头（Range 在后续行里）
            StringBuilder head = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null && line.length() > 0) {
                head.append(line).append("\r\n");
            }
            boolean isHead = req.startsWith("HEAD ");
            long rangeStart = 0;
            String range = header(head.toString(), "Range");
            if (range != null && range.startsWith("bytes=")) {
                String v = range.substring(6).split("-")[0];
                try {
                    rangeStart = Long.parseLong(v.trim());
                } catch (Throwable ignored) {
                }
            }
            SmbFile file = currentSmbFile;
            long total = file.length();
            if (rangeStart < 0 || rangeStart >= total) {
                rangeStart = 0;
            }
            in = new SmbFileInputStream(file);
            if (rangeStart > 0) {
                long skip = rangeStart;
                while (skip > 0) {
                    long s = in.skip(skip);
                    if (s <= 0) {
                        break;
                    }
                    skip -= s;
                }
            }
            OutputStream os = client.getOutputStream();
            long remain = total - rangeStart;
            StringBuilder hdr = new StringBuilder();
            hdr.append("HTTP/1.1 ").append(rangeStart > 0 ? "206 Partial Content" : "200 OK").append("\r\n")
                    .append("Content-Type: video/mp4\r\n")
                    .append("Accept-Ranges: bytes\r\n")
                    .append("Content-Length: ").append(remain).append("\r\n");
            if (rangeStart > 0) {
                hdr.append("Content-Range: bytes ").append(rangeStart).append("-")
                        .append(total - 1).append("/").append(total).append("\r\n");
            }
            hdr.append("Connection: close\r\n\r\n");
            os.write(hdr.toString().getBytes("ASCII"));
            os.flush();
            if (isHead) {
                return;
            }
            byte[] buf = new byte[65536];
            int n;
            while (remain > 0 && (n = in.read(buf, 0, (int) Math.min(buf.length, remain))) > 0) {
                os.write(buf, 0, n);
                remain -= n;
            }
            os.flush();
        } catch (Throwable ignored) {
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
            try {
                client.close();
            } catch (Throwable ignored) {
            }
        }
    }

    public static void stopSmbProxy() {
        proxyRunning = false;
        if (proxyServer != null) {
            try {
                proxyServer.close();
            } catch (Throwable ignored) {
            }
            proxyServer = null;
        }
        currentSmbFile = null;
    }
}

package com.tvdesk.desk;

import android.content.Context;

import jcifs.smb.NtlmPasswordAuthentication;
import jcifs.smb.SmbFile;
import jcifs.smb.SmbFileInputStream;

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
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
        if (!s.startsWith("smb://")) {
            s = "smb://" + s;
        }
        while (s.contains("//") && s.indexOf("//") != 5) {
            s = s.replace("//", "/");
        }
        if (!s.endsWith("/")) {
            s += "/";
        }
        return s;
    }

    private static NtlmPasswordAuthentication auth(String user, String pass) {
        String u = user == null ? "" : user.trim();
        String p = pass == null ? "" : pass;
        if (u.length() == 0) {
            return null; // 匿名
        }
        String domain = "";
        int slash = u.indexOf('\\');
        if (slash >= 0) {
            domain = u.substring(0, slash);
            u = u.substring(slash + 1);
        }
        return new NtlmPasswordAuthentication(domain, u, p);
    }

    /** 列出 SMB 目录（含子目录与视频文件） */
    public static List<Item> listSmb(String path, String user, String pass) throws Exception {
        String url = normalizeSmbPath(path);
        NtlmPasswordAuthentication auth = auth(user, pass);
        SmbFile dir = auth == null ? new SmbFile(url) : new SmbFile(url, auth);
        dir.setConnectTimeout(6000);
        dir.setReadTimeout(6000);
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

    // ===================== DLNA / UPnP =====================

    /** SSDP 发现同网段 UPnP 媒体服务器，返回设备描述 URL */
    public static List<String> discoverMediaServers(int timeoutMs) {
        List<String> locations = new ArrayList<String>();
        Set<String> seen = new HashSet<String>();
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
            NtlmPasswordAuthentication ntlm = parseAuth(auth);
            currentSmbFile = ntlm == null ? new SmbFile(smbUrl) : new SmbFile(smbUrl, ntlm);
            currentSmbFile.setConnectTimeout(8000);
            currentSmbFile.setReadTimeout(15000);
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

    private static NtlmPasswordAuthentication parseAuth(String auth) {
        if (auth == null || auth.length() == 0) {
            return null;
        }
        String[] parts = auth.split("\n", -1);
        if (parts.length < 2) {
            return null;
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

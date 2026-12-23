package com.tvdesk.desk;

import android.content.Context;
import android.provider.Settings;
import android.util.Base64;

import java.security.MessageDigest;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 网络共享凭据的本地加密。
 * 密钥由设备 ANDROID_ID + 固定盐经 SHA-256 派生（16 字节 AES key），
 * 因此换设备后无法解密旧凭据；密文以 Base64 文本存进 SharedPreferences / 备份 JSON。
 * 说明：密钥随 APK 分发，属轻度保护，主要避免明文直接可见。
 */
public final class NetCrypto {

    private static final String SALT = "tvdesk-netshare-v1";
    private static final byte[] IV = {
            0x54, 0x56, 0x44, 0x45, 0x53, 0x4B, 0x31, 0x32,
            0x33, 0x34, 0x35, 0x36, 0x37, 0x38, 0x39, 0x30
    };

    private NetCrypto() {
    }

    private static SecretKeySpec key(Context ctx) {
        String deviceId = "";
        try {
            deviceId = Settings.Secure.getString(ctx.getContentResolver(),
                    Settings.Secure.ANDROID_ID);
        } catch (Throwable ignored) {
        }
        if (deviceId == null) {
            deviceId = "";
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] raw = md.digest((deviceId + "|" + SALT).getBytes("UTF-8"));
            return new SecretKeySpec(Arrays.copyOf(raw, 16), "AES");
        } catch (Throwable t) {
            return new SecretKeySpec((SALT + "0123456789abcdef").substring(0, 16).getBytes(), "AES");
        }
    }

    /** 加密明文，失败返回原串（避免丢数据） */
    public static String encrypt(Context ctx, String plain) {
        if (plain == null || plain.length() == 0) {
            return "";
        }
        try {
            Cipher c = Cipher.getInstance("AES/CBC/PKCS5Padding");
            c.init(Cipher.ENCRYPT_MODE, key(ctx), new IvParameterSpec(IV));
            return Base64.encodeToString(c.doFinal(plain.getBytes("UTF-8")), Base64.NO_WRAP);
        } catch (Throwable t) {
            return plain;
        }
    }

    /** 解密密文，失败返回空串 */
    public static String decrypt(Context ctx, String cipherText) {
        if (cipherText == null || cipherText.length() == 0) {
            return "";
        }
        try {
            Cipher c = Cipher.getInstance("AES/CBC/PKCS5Padding");
            c.init(Cipher.DECRYPT_MODE, key(ctx), new IvParameterSpec(IV));
            return new String(c.doFinal(Base64.decode(cipherText, Base64.NO_WRAP)), "UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }
}

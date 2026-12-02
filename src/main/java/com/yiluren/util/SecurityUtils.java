package com.yiluren.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * JWT 与密码工具（手写实现，避免引入额外依赖）
 * - 密码：SHA-256(salt + 明文) 的十六进制
 * - JWT ：HS256，payload 只放 userId 与过期时间
 */
public class SecurityUtils {

    private static final String SECRET = "yiluren-campus-lost-and-found-secret-key-2026";
    private static final long EXPIRE_MS = 72L * 3600 * 1000;
    private static final Base64.Encoder B64E = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64D = Base64.getUrlDecoder();

    public static String randomSalt() {
        byte[] b = new byte[4];
        new SecureRandom().nextBytes(b);
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    public static String hashPassword(String salt, String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest((salt + raw).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte x : d) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("密码加密失败", e);
        }
    }

    public static String sign(Long userId) {
        long exp = System.currentTimeMillis() + EXPIRE_MS;
        String head = B64E.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String body = B64E.encodeToString(("{\"sub\":\"" + userId + "\",\"exp\":" + exp + "}").getBytes(StandardCharsets.UTF_8));
        String sign = hmac(head + "." + body);
        return head + "." + body + "." + sign;
    }

    /** 校验并返回 userId，非法或过期返回 null */
    public static Long verify(String token) {
        try {
            if (token == null) return null;
            if (token.startsWith("Bearer ")) token = token.substring(7);
            String[] p = token.split("\\.");
            if (p.length != 3) return null;
            if (!hmac(p[0] + "." + p[1]).equals(p[2])) return null;
            String json = new String(B64D.decode(p[1]), StandardCharsets.UTF_8);
            String sub = json.replaceAll(".*\"sub\":\"(\\d+)\".*", "$1");
            String exp = json.replaceAll(".*\"exp\":(\\d+).*", "$1");
            if (System.currentTimeMillis() > Long.parseLong(exp)) return null;
            return Long.parseLong(sub);
        } catch (Exception e) {
            return null;
        }
    }

    private static String hmac(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return B64E.encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new RuntimeException("签名失败", e);
        }
    }
}

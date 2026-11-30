package com.grainshield.p1;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * P1 登录与权限 · 高兴
 *
 * 密码策略。分工 TODO 要求「密码改为加密存储」，这里给出一期可落地的最小实现：
 *   - encode()：SHA-256 + 固定盐，新增用户 / 重置密码时写入哈希
 *   - matches()：兼容两种存量数据 —— db/demo_data.sql 为演示方便预置的是明文，
 *     直接比明文；已哈希的一律按哈希比。这样演示账号 admin/123456 仍能登录，
 *     不会因为「加了加密」就制造新的前后矛盾。
 *
 * 为什么不用 BCrypt / 加随机盐：一期是课程演示系统，老师在评语里明确指出
 * 「加密写得比较超前却没有说明具体怎么实现」。这里保持算法透明、代码可读、
 * 有单测可验证；二期若上生产，只需替换本类为 BCryptPasswordEncoder，
 * AuthService 一行都不用改（依赖的是 matches/encode 两个方法，不是具体算法）。
 */
@Component
public class PasswordEncoder {

    private static final String SALT = "grain-shield::p1::v1::";

    public String encode(String raw) {
        if (raw == null) raw = "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((SALT + raw).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    /** 兼容演示用的明文密码与已哈希密码，避免一刀切改造导致演示账号失效 */
    public boolean matches(String raw, String stored) {
        if (stored == null || raw == null) return false;
        if (looksHashed(stored)) return stored.equals(encode(raw));
        return stored.equals(raw);
    }

    /** 存量明文密码在改密时统一升级为哈希 */
    public String upgradeIfPlain(String stored) {
        return looksHashed(stored) ? stored : encode(stored);
    }

    private static boolean looksHashed(String s) {
        return s.length() == 64 && s.matches("[0-9a-f]{64}");
    }
}

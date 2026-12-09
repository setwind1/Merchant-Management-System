package team1.merchant.common.crypto;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * 手机号 / 身份证号加解密与脱敏（技术设计 4.4.3）。
 *
 * <p>存储口径：{@code *_cipher} 存 AES-256-GCM 密文（Base64，IV 前置），
 * {@code *_hash} 存 SHA-256 十六进制，用于唯一性校验与精确查询——加密后的列
 * 无法直接用于 where，所以必须有一列哈希。</p>
 *
 * <p>日志与接口出口一律用 {@link #mask(String)}，只在管理员核验等场景解密。</p>
 */
@Component
@RequiredArgsConstructor
public class PhoneCryptor {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int KEY_LENGTH_BYTES = 32;
    private static final int IV_LENGTH_BYTES = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final String HASH_ALGORITHM = "SHA-256";
    private static final int MASK_PREFIX = 3;
    private static final int MASK_SUFFIX = 4;

    private final CryptoProperties cryptoProperties;
    private final SecureRandom secureRandom = new SecureRandom();

    private SecretKeySpec secretKey;

    @PostConstruct
    public void init() {
        String raw = cryptoProperties.getAesKey();
        if (!StringUtils.hasText(raw)) {
            throw new IllegalStateException("crypto.aes-key 未配置，拒绝启动");
        }
        byte[] keyBytes = decodeKey(raw);
        if (keyBytes.length != KEY_LENGTH_BYTES) {
            throw new IllegalStateException("crypto.aes-key 必须为 32 字节（AES-256），当前 " + keyBytes.length + " 字节");
        }
        this.secretKey = new SecretKeySpec(keyBytes, "AES");
    }

    /**
     * 加密：输出 {@code Base64(IV || 密文)}。
     */
    public String encrypt(String plain) {
        if (plain == null) {
            return null;
        }
        try {
            byte[] iv = new byte[IV_LENGTH_BYTES];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));

            byte[] payload = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, payload, 0, iv.length);
            System.arraycopy(encrypted, 0, payload, iv.length, encrypted.length);
            return Base64.getEncoder().encodeToString(payload);
        } catch (Exception e) {
            throw new BizException(ErrorCode.SYSTEM_BUSY, "敏感数据加密失败");
        }
    }

    /**
     * 解密，密文非法时返回 {@code null}（调用方决定是否报错，日志里不抛堆栈）。
     */
    public String decrypt(String cipherText) {
        if (!StringUtils.hasText(cipherText)) {
            return null;
        }
        try {
            byte[] payload = Base64.getDecoder().decode(cipherText);
            if (payload.length <= IV_LENGTH_BYTES) {
                return null;
            }
            byte[] iv = new byte[IV_LENGTH_BYTES];
            System.arraycopy(payload, 0, iv, 0, IV_LENGTH_BYTES);
            byte[] encrypted = new byte[payload.length - IV_LENGTH_BYTES];
            System.arraycopy(payload, IV_LENGTH_BYTES, encrypted, 0, encrypted.length);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 哈希：SHA-256 十六进制（64 字符，与 account.phone_hash 的 char(64) 对齐）。
     */
    public String hash(String plain) {
        if (plain == null) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance(HASH_ALGORITHM);
            byte[] hash = digest.digest(plain.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JDK 不支持 SHA-256", e);
        }
    }

    /**
     * 脱敏：手机号保留前 3 后 4，其他值保留首尾。
     */
    public String mask(String plain) {
        if (!StringUtils.hasText(plain)) {
            return null;
        }
        if (plain.length() <= MASK_PREFIX + MASK_SUFFIX) {
            return "****";
        }
        return plain.substring(0, MASK_PREFIX)
                + "*".repeat(plain.length() - MASK_PREFIX - MASK_SUFFIX)
                + plain.substring(plain.length() - MASK_SUFFIX);
    }

    /**
     * 兼容两种密钥写法：32 字符原文，或 Base64 编码的 32 字节。
     */
    private byte[] decodeKey(String raw) {
        byte[] direct = raw.getBytes(StandardCharsets.UTF_8);
        if (direct.length == KEY_LENGTH_BYTES) {
            return direct;
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(raw);
            if (decoded.length == KEY_LENGTH_BYTES) {
                return decoded;
            }
        } catch (IllegalArgumentException ignored) {
            // 不是合法 Base64，落到下面的长度校验
        }
        return direct;
    }
}

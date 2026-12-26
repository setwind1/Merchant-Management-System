package team1.merchant.auth.token;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import team1.merchant.common.port.AdminTokenValidationPort;
import team1.merchant.common.properties.JwtProperties;
import team1.merchant.common.security.LoginUser;
import team1.merchant.common.security.Role;
import team1.merchant.infra.cache.RedisKeys;
import team1.merchant.infra.cache.RedisService;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * JWT 签发与校验（见《后端总体设计文档》5.6、技术设计 4.4.2）。
 *
 * <p>令牌是唯一的身份来源：claims 里只放 {@code sub / role / mid / jti / iss / exp}，
 * 不放昵称、手机号等可变或敏感信息。切换身份必须重新签发，前端传 role 无效。</p>
 *
 * <p>校验顺序（5.4）：签名与过期 → 黑名单（注销）→ 账号级阻断（封禁/注销）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JwtTokenService {

    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_MERCHANT_ID = "mid";
    /** 管理端令牌版本声明，与 admin.token_version 对应。 */
    private static final String CLAIM_ADMIN_TOKEN_VERSION = "tv";
    private static final int MIN_SECRET_LENGTH = 32;
    private static final int MIN_EXPIRE_DAYS = 1;

    private final JwtProperties properties;
    private final RedisService redisService;
    private final AdminTokenValidationPort adminTokenValidationPort;

    private SecretKey secretKey;

    @PostConstruct
    public void init() {
        String secret = properties.getSecret();
        if (!StringUtils.hasText(secret) || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_LENGTH) {
            throw new IllegalStateException("jwt.secret 至少 32 字节，拒绝启动");
        }
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 签发令牌。
     *
     * @param subjectId  主体 ID：用户/商家身份传 accountId，管理端传 adminId
     * @param role       当前身份
     * @param merchantId 商家档案 ID（仅商家身份）
     */
    public IssuedToken issue(Long subjectId, Role role, Long merchantId) {
        return issue(subjectId, role, merchantId, null);
    }

    /**
     * 签发令牌（管理端带令牌版本）。
     *
     * @param adminTokenVersion 管理端 token_version；非 ADMIN 身份传 {@code null}
     */
    public IssuedToken issue(Long subjectId, Role role, Long merchantId, Integer adminTokenVersion) {
        if (subjectId == null || role == null) {
            throw new IllegalArgumentException("签发令牌缺少主体或身份");
        }
        Instant now = Instant.now();
        Instant expireAt = now.plus(Duration.ofDays(Math.max(MIN_EXPIRE_DAYS, properties.getExpireDays())));
        String jti = UUID.randomUUID().toString().replace("-", "");

        JwtBuilder builder = Jwts.builder()
                .subject(String.valueOf(subjectId))
                .id(jti)
                .issuer(properties.getIssuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expireAt))
                .claim(CLAIM_ROLE, role.name());
        // 数值型 claim 在反序列化时可能是 Integer 或 Long，统一写成字符串避免类型歧义
        if (merchantId != null) {
            builder.claim(CLAIM_MERCHANT_ID, String.valueOf(merchantId));
        }
        if (role == Role.ADMIN) {
            if (adminTokenVersion == null) {
                throw new IllegalArgumentException("管理端令牌缺少 token_version");
            }
            builder.claim(CLAIM_ADMIN_TOKEN_VERSION, adminTokenVersion);
        }

        String token = builder.signWith(secretKey, Jwts.SIG.HS256).compact();
        return new IssuedToken(token, jti, Duration.between(now, expireAt).toSeconds());
    }

    /**
     * 解析并校验令牌。
     *
     * @return 有效时返回登录身份；签名错误、过期、已注销、账号被封禁时返回 {@code null}
     */
    public LoginUser parse(String token) {
        if (!StringUtils.hasText(token)) {
            return null;
        }
        try {
            Claims claims = parseClaims(token);
            String roleText = claims.get(CLAIM_ROLE, String.class);
            String subject = claims.getSubject();
            String jti = claims.getId();
            if (!StringUtils.hasText(roleText) || !StringUtils.hasText(subject) || !StringUtils.hasText(jti)) {
                return null;
            }

            Role role = Role.valueOf(roleText);
            Long subjectId = Long.valueOf(subject);
            Long accountId = role == Role.ADMIN ? null : subjectId;
            Long adminId = role == Role.ADMIN ? subjectId : null;

            Long merchantId = null;
            String mid = claims.get(CLAIM_MERCHANT_ID, String.class);
            if (StringUtils.hasText(mid)) {
                merchantId = Long.valueOf(mid);
            }
            if (role == Role.MERCHANT && merchantId == null) {
                // 商家身份必须带商家档案 ID，否则后续归属校验无从谈起
                return null;
            }

            if (redisService.hasKey(RedisKeys.authBlack(jti))) {
                return null;
            }
            if (accountId != null && redisService.hasKey(RedisKeys.authBlockedAccount(accountId))) {
                return null;
            }
            if (role == Role.ADMIN) {
                // 管理端令牌额外校验当前管理员状态与令牌版本：停用、改密、重置密码后旧令牌全部失效。
                // 该检查不依赖 @RequireModule，字典/统计等无模块注解的管理端接口同样会被拦截。
                Object tvValue = claims.get(CLAIM_ADMIN_TOKEN_VERSION);
                if (!(tvValue instanceof Number tvNumber) || adminId == null) {
                    return null;
                }
                if (!adminTokenValidationPort.isTokenValid(adminId, tvNumber.longValue())) {
                    return null;
                }
            }
            return new LoginUser(accountId, role, merchantId, adminId, jti);
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("令牌校验失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 注销：把 jti 写入黑名单，剩余有效期后自动清理（7 天，与令牌一致）。
     */
    public void revoke(String token) {
        if (!StringUtils.hasText(token)) {
            return;
        }
        try {
            Claims claims = parseClaims(token);
            String jti = claims.getId();
            Date expiration = claims.getExpiration();
            if (!StringUtils.hasText(jti) || expiration == null) {
                return;
            }
            long remainingSeconds = (expiration.getTime() - System.currentTimeMillis()) / 1000;
            if (remainingSeconds > 0) {
                redisService.set(RedisKeys.authBlack(jti), "1", Duration.ofSeconds(remainingSeconds));
            }
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("注销时令牌已失效: {}", e.getMessage());
        }
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .requireIssuer(properties.getIssuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}

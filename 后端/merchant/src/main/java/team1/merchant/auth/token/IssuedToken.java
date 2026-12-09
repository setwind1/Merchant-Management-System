package team1.merchant.auth.token;

/**
 * 签发结果。
 *
 * @param token              令牌原文
 * @param jti                令牌唯一标识，注销时写入黑名单
 * @param expiresInSeconds   剩余有效期（秒），响应给前端用于静默续期
 */
public record IssuedToken(String token, String jti, long expiresInSeconds) {
}

package team1.merchant.infra.wx;

/**
 * 微信登录换取到的会话信息（技术设计 7.1.1）。
 *
 * <p>{@code sessionKey} 只在服务端内存中使用，不返回前端、不落库。</p>
 */
public record WxSession(String openid, String unionid, String sessionKey) {
}

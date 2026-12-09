package team1.merchant.auth.service;

import team1.merchant.auth.dto.BindPhoneRequest;
import team1.merchant.auth.dto.LoginRequest;
import team1.merchant.auth.dto.LoginResponse;
import team1.merchant.auth.dto.SmsCodeRequest;
import team1.merchant.common.security.Role;

/**
 * 认证服务：登录、身份切换、注销、手机号绑定（auth 模块无表，令牌走 Redis）。
 */
public interface AuthService {

    /**
     * 微信登录：code 换 openid → 匹配或建号 → 解析可选身份 → 签发令牌。
     */
    LoginResponse login(LoginRequest request);

    /**
     * 切换身份：校验目标档案存在后重新签发令牌。
     */
    LoginResponse switchRole(Role target);

    /**
     * 注销：把当前令牌的 jti 写入黑名单。
     *
     * @param token 当前请求携带的令牌
     */
    void logout(String token);

    /**
     * 绑定手机号：校验验证码与唯一性，密文 + 哈希写入账号。
     */
    void bindPhone(BindPhoneRequest request);

    /**
     * 发送短信验证码。
     */
    void sendSmsCode(SmsCodeRequest request);
}

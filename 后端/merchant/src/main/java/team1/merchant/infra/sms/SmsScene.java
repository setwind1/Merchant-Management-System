package team1.merchant.infra.sms;

/**
 * 短信验证码使用场景。
 *
 * <p>同一个手机号同一时刻只保留一个验证码，验证时必须场景一致，避免
 * “绑定手机号的验证码被拿去走商家登录”。</p>
 */
public enum SmsScene {

    /** 用户绑定手机号（3.1.1、3.1.2）。 */
    BIND_PHONE,

    /** 商家手机号验证码登录（4.2，备用登录方式）。 */
    MERCHANT_LOGIN
}

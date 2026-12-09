package team1.merchant.common.security;

/**
 * 身份（会话角色）。与 JWT claims 中的 {@code role} 一一对应（见 5.1、5.4）。
 *
 * <p>身份不是请求参数：前端传 {@code role=merchant} 无效，切换身份必须重新签发令牌。</p>
 */
public enum Role {

    /** 用户身份：/api/app/user/** */
    USER,

    /** 商家身份：/api/app/merchant/** */
    MERCHANT,

    /** 管理端：/api/admin/** */
    ADMIN
}

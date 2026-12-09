package team1.merchant.auth.dto;

import team1.merchant.common.security.Role;

import java.util.List;

/**
 * 登录 / 切换身份的统一响应。
 *
 * <p>前端拿到后按 {@code role} 决定进入哪个 tabBar，按 {@code roles} 决定是否显示
 * “切换身份”；{@code needBindPhone=true} 时先引导绑定手机号（BR-04：未绑定
 * 可以浏览，但不能下单）。</p>
 *
 * @param token          访问令牌
 * @param tokenType      固定 Bearer
 * @param expiresIn      剩余有效期（秒）
 * @param role           本次身份
 * @param accountId      账号 ID
 * @param merchantId     商家档案 ID（商家身份时）
 * @param merchantStatus 商家状态（有商家档案时），待审核/已驳回时前端跳入驻审核页
 * @param roles          该账号可选的全部身份
 * @param needBindPhone  是否还需要绑定手机号
 * @param nickname       昵称（首次登录已建档）
 * @param avatar         头像
 */
public record LoginResponse(
        String token,
        String tokenType,
        long expiresIn,
        Role role,
        Long accountId,
        Long merchantId,
        String merchantStatus,
        List<Role> roles,
        boolean needBindPhone,
        String nickname,
        String avatar
) {
}

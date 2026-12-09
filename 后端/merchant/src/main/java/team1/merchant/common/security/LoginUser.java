package team1.merchant.common.security;

/**
 * 当前登录身份，由 JWT 解析后写入 {@link CurrentUserHolder}。
 *
 * <p>只放令牌里携带的最小信息：不放昵称、手机号等可变或敏感字段（见 5.6）。
 * 管理端令牌没有 accountId，用 adminId 标识操作人。</p>
 *
 * @param accountId  账号 ID（用户/商家身份必填）
 * @param role       当前身份
 * @param merchantId 商家档案 ID（仅商家身份）
 * @param adminId    管理员 ID（仅管理端）
 * @param jti        令牌唯一标识，注销时写入 Redis 黑名单
 */
public record LoginUser(Long accountId, Role role, Long merchantId, Long adminId, String jti) {

    public boolean isUser() {
        return role == Role.USER;
    }

    public boolean isMerchant() {
        return role == Role.MERCHANT;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    /**
     * 审计日志里的“操作人 ID”：管理端用 admin.id，其余用 account.id。
     */
    public Long operatorId() {
        return role == Role.ADMIN ? adminId : accountId;
    }
}

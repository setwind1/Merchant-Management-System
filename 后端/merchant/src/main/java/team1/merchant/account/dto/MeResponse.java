package team1.merchant.account.dto;

/**
 * 个人中心资料视图（3.10、表 19 的可见范围）。
 *
 * <p>手机号只给脱敏值；openid、unionid 一律不返回（5.7.3）。</p>
 *
 * @param accountId    账号 ID（Long 会序列化为字符串）
 * @param nickname     昵称
 * @param avatar       头像 URL
 * @param gender       性别
 * @param commonRemark 常用备注
 * @param phone        脱敏手机号，如 138****1234；未绑定时为 null
 * @param needBindPhone 是否需要绑定手机号
 * @param role         当前身份
 * @param merchantId   商家档案 ID（商家身份时）
 * @param merchantStatus 商家状态（有商家档案时），用于前端引导入驻审核页
 */
public record MeResponse(
        Long accountId,
        String nickname,
        String avatar,
        String gender,
        String commonRemark,
        String phone,
        boolean needBindPhone,
        String role,
        Long merchantId,
        String merchantStatus
) {
}

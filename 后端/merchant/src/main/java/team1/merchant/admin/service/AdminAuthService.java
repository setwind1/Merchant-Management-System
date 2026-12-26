package team1.merchant.admin.service;

import team1.merchant.admin.dto.AdminLoginRequest;
import team1.merchant.admin.dto.AdminLoginResponse;

/**
 * 管理端认证服务（5.1）。
 */
public interface AdminAuthService {

    /**
     * 登录：验证码 → 账号状态与锁定 → 密码 → 签发 ADMIN 令牌。
     *
     * @param ip 登录 IP，写入最近登录记录
     */
    AdminLoginResponse login(AdminLoginRequest request, String ip);

    /**
     * 注销：把当前令牌 jti 写入黑名单。
     */
    void logout(String token);

    /**
     * 管理员修改自身密码：校验原密码与强度，更新哈希并递增令牌版本，
     * 使其所有已签发令牌（含当前会话）失效。
     */
    void changePassword(Long adminId, String oldPassword, String newPassword);
}

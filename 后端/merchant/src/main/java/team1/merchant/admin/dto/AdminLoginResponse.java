package team1.merchant.admin.dto;

import java.util.List;

/**
 * 管理端登录响应。
 *
 * @param superAdmin 是否超级管理员
 * @param modules    拥有的模块权限（超级管理员返回全部）
 */
public record AdminLoginResponse(
        String token,
        String tokenType,
        long expiresIn,
        Long adminId,
        String username,
        String realName,
        boolean superAdmin,
        List<String> modules
) {
}

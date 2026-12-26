package team1.merchant.admin.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端管理员详情视图（不含 passwordHash / tokenVersion）。
 */
public record AdminView(
        Long adminId,
        String username,
        String realName,
        boolean superAdmin,
        String status,
        List<String> modules,
        LocalDateTime lastLoginTime,
        String lastLoginIp,
        LocalDateTime createTime
) {
}

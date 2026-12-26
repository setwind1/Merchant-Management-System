package team1.merchant.admin.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team1.merchant.admin.entity.Admin;
import team1.merchant.admin.mapper.AdminMapper;
import team1.merchant.common.port.AdminTokenValidationPort;

/**
 * 管理端令牌有效性端口实现。
 *
 * <p>只依赖 {@code AdminMapper}，不依赖 {@code AdminAuthServiceImpl} 或 {@code JwtTokenService}，
 * 避免形成 bean 循环依赖。{@code AdminMapper} 已配置逻辑删除，已删除的管理员查询不到。</p>
 */
@Component
@RequiredArgsConstructor
public class AdminTokenValidationPortImpl implements AdminTokenValidationPort {

    private static final String STATUS_ENABLED = "ENABLED";

    private final AdminMapper adminMapper;

    @Override
    public boolean isTokenValid(Long adminId, long tokenVersion) {
        if (adminId == null) {
            return false;
        }
        Admin admin = adminMapper.selectOne(new LambdaQueryWrapper<Admin>()
                .eq(Admin::getId, adminId)
                .last("limit 1"));
        if (admin == null) {
            return false;
        }
        if (!STATUS_ENABLED.equals(admin.getStatus())) {
            return false;
        }
        return admin.getTokenVersion() != null && admin.getTokenVersion() == tokenVersion;
    }
}

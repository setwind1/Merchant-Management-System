package team1.merchant.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import team1.merchant.admin.entity.Admin;
import team1.merchant.admin.mapper.AdminMapper;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端名称聚合：批量取管理员姓名、商家摊位名称。
 *
 * <p>由 admin 层统一聚合，避免业务服务反向依赖 admin 表；业务列表补展示名时只查一次，
 * 避免 N+1。已逻辑删除的管理员/商家查询不到，返回缺失值由前端用 ID 兜底；停用不影响姓名返回。</p>
 */
@Service
@RequiredArgsConstructor
public class AdminNameService {

    private final AdminMapper adminMapper;

    public Map<Long, String> adminNames(Collection<Long> adminIds) {
        Map<Long, String> names = new HashMap<>();
        if (adminIds == null || adminIds.isEmpty()) {
            return names;
        }
        List<Long> ids = adminIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return names;
        }
        for (Admin admin : adminMapper.selectList(new LambdaQueryWrapper<Admin>()
                .in(Admin::getId, ids)
                .select(Admin::getId, Admin::getRealName, Admin::getUsername))) {
            names.put(admin.getId(), admin.getRealName() != null ? admin.getRealName() : admin.getUsername());
        }
        return names;
    }
}

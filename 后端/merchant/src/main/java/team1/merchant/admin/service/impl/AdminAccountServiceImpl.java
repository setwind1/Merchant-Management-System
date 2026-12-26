package team1.merchant.admin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import team1.merchant.admin.dto.AdminCreateRequest;
import team1.merchant.admin.dto.AdminResetPasswordRequest;
import team1.merchant.admin.dto.AdminUpdateRequest;
import team1.merchant.admin.dto.AdminView;
import team1.merchant.admin.entity.Admin;
import team1.merchant.admin.entity.AdminModulePermission;
import team1.merchant.admin.enums.AdminModule;
import team1.merchant.admin.mapper.AdminMapper;
import team1.merchant.admin.mapper.AdminModulePermissionMapper;
import team1.merchant.admin.service.AdminAccountService;
import team1.merchant.admin.service.AdminPasswordPolicy;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.audit.AuditLog;
import team1.merchant.common.audit.AuditLogContext;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 管理员账号管理实现（规格 5.1）。
 *
 * <p>约束：</p>
 * <ul>
 *   <li>只有超级管理员可调用（Controller 上 {@code @RequireSuperAdmin}）；</li>
 *   <li>不能停用自己；不能停用最后一个启用中的超级管理员；</li>
 *   <li>{@code isSuper} 不能通过接口授予或取消，只能由系统初始化内置；</li>
 *   <li>{@code modules} 为空/null 的语义：新增默认全部模块；修改/新增显式空数组表示无模块权限；</li>
 *   <li>停用、重置密码时递增目标管理员 token_version，使其已签发令牌全部失效。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAccountServiceImpl implements AdminAccountService {

    private static final String STATUS_ENABLED = "ENABLED";
    private static final String STATUS_DISABLED = "DISABLED";
    private static final String MODULE_ADMIN_ACCOUNT = "ADMIN_ACCOUNT";
    private static final String OBJECT_TYPE_ADMIN = "ADMIN";

    private final AdminMapper adminMapper;
    private final AdminModulePermissionMapper permissionMapper;
    private final PasswordEncoder passwordEncoder;

    // ===================== 查询 =====================

    @Override
    public PageResult<AdminView> list(String keyword, String status, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? 10 : Math.min(size, 100);
        LambdaQueryWrapper<Admin> wrapper = new LambdaQueryWrapper<Admin>()
                .eq(StringUtils.hasText(status), Admin::getStatus, status)
                .orderByDesc(Admin::getCreateTime);
        if (StringUtils.hasText(keyword)) {
            String value = keyword.trim();
            wrapper.and(w -> w.like(Admin::getUsername, value).or().like(Admin::getRealName, value));
        }
        Page<Admin> result = adminMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<Long> ids = result.getRecords().stream().map(Admin::getId).toList();
        Map<Long, List<String>> modulesByAdmin = modulesByAdmin(ids);
        List<AdminView> views = result.getRecords().stream()
                .map(admin -> toView(admin, modulesByAdmin.get(admin.getId())))
                .toList();
        return PageResult.of(views, result.getTotal(), pageNo, pageSize);
    }

    @Override
    public AdminView detail(Long adminId) {
        Admin admin = requireAdmin(adminId);
        return toView(admin, modulesOf(admin));
    }

    @Override
    public List<String> allModules() {
        return Arrays.stream(AdminModule.values()).map(Enum::name).toList();
    }

    // ===================== 写操作 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = MODULE_ADMIN_ACCOUNT, action = "CREATE", objectType = OBJECT_TYPE_ADMIN)
    public AdminView create(Long operatorAdminId, AdminCreateRequest request) {
        String username = request.username() == null ? null : request.username().trim();
        if (!StringUtils.hasText(username)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "账号不能为空");
        }
        AdminPasswordPolicy.validate(request.password());
        Long exists = adminMapper.selectCount(new LambdaQueryWrapper<Admin>()
                .eq(Admin::getUsername, username));
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.ADMIN_USERNAME_EXISTS);
        }
        List<String> modules = request.modules() == null ? allModules() : normalizeModules(request.modules());

        Admin admin = new Admin();
        admin.setUsername(username);
        admin.setPasswordHash(passwordEncoder.encode(request.password()));
        admin.setRealName(StringUtils.hasText(request.realName()) ? request.realName().trim() : null);
        admin.setIsSuper(0);
        admin.setStatus(STATUS_ENABLED);
        admin.setLoginFailCount(0);
        admin.setTokenVersion(1);
        try {
            adminMapper.insert(admin);
        } catch (DuplicateKeyException e) {
            // 同名账号可能已被逻辑删除但仍然占用唯一索引
            throw new BizException(ErrorCode.ADMIN_USERNAME_EXISTS);
        }
        if (!modules.isEmpty()) {
            saveModules(admin.getId(), modules);
        }
        AuditLogContext.objectId(admin.getId());
        AuditLogContext.snapshotAfter(toView(admin, modules));
        log.info("新增管理员 adminId={} username={} operator={}", admin.getId(), username, operatorAdminId);
        return toView(admin, modules);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = MODULE_ADMIN_ACCOUNT, action = "UPDATE", objectType = OBJECT_TYPE_ADMIN,
            objectIdParam = "adminId")
    public AdminView update(Long operatorAdminId, Long adminId, AdminUpdateRequest request) {
        Admin admin = requireAdmin(adminId);
        AuditLogContext.snapshotBefore(detail(adminId));

        if (request.realName() != null) {
            adminMapper.update(null, new LambdaUpdateWrapper<Admin>()
                    .eq(Admin::getId, adminId)
                    .set(Admin::getRealName,
                            StringUtils.hasText(request.realName()) ? request.realName().trim() : null));
        }
        if (request.modules() != null && !Integer.valueOf(1).equals(admin.getIsSuper())) {
            List<String> modules = normalizeModules(request.modules());
            permissionMapper.delete(new LambdaQueryWrapper<AdminModulePermission>()
                    .eq(AdminModulePermission::getAdminId, adminId));
            if (!modules.isEmpty()) {
                saveModules(adminId, modules);
            }
        }
        // 超级管理员的模块权限固定为全部，更新接口忽略其 modules
        Admin latest = requireAdmin(adminId);
        AdminView view = toView(latest, modulesOf(latest));
        AuditLogContext.snapshotAfter(view);
        log.info("修改管理员 adminId={} operator={}", adminId, operatorAdminId);
        return view;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = MODULE_ADMIN_ACCOUNT, action = "RESUME", objectType = OBJECT_TYPE_ADMIN,
            objectIdParam = "adminId")
    public AdminView enable(Long operatorAdminId, Long adminId) {
        Admin admin = requireAdmin(adminId);
        AuditLogContext.snapshotBefore(detail(adminId));
        applyStatusChange(operatorAdminId, admin, STATUS_ENABLED);
        AdminView view = detail(adminId);
        AuditLogContext.snapshotAfter(view);
        log.info("启用管理员 adminId={} operator={}", adminId, operatorAdminId);
        return view;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = MODULE_ADMIN_ACCOUNT, action = "STOP", objectType = OBJECT_TYPE_ADMIN,
            objectIdParam = "adminId")
    public AdminView disable(Long operatorAdminId, Long adminId) {
        Admin admin = requireAdmin(adminId);
        AuditLogContext.snapshotBefore(detail(adminId));
        applyStatusChange(operatorAdminId, admin, STATUS_DISABLED);
        AdminView view = detail(adminId);
        AuditLogContext.snapshotAfter(view);
        log.info("停用管理员 adminId={} operator={}", adminId, operatorAdminId);
        return view;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = MODULE_ADMIN_ACCOUNT, action = "RESET_PASSWORD", objectType = OBJECT_TYPE_ADMIN,
            sensitive = true, objectIdParam = "adminId")
    public void resetPassword(Long operatorAdminId, Long adminId, AdminResetPasswordRequest request) {
        // reasonParam 只能取顶层参数，这里显式登记理由并前置校验，供敏感审计使用
        if (!StringUtils.hasText(request.reason())) {
            throw new BizException(ErrorCode.REASON_REQUIRED);
        }
        AuditLogContext.reason(request.reason());
        Admin admin = requireAdmin(adminId);
        if (adminId.equals(operatorAdminId)) {
            throw new BizException(ErrorCode.ADMIN_ACCOUNT_OPERATION_ILLEGAL, "不能通过重置接口修改自己的密码，请使用修改密码功能");
        }
        AdminPasswordPolicy.validate(request.newPassword());
        AuditLogContext.snapshotBefore(detail(adminId));

        adminMapper.update(null, new LambdaUpdateWrapper<Admin>()
                .eq(Admin::getId, adminId)
                .set(Admin::getPasswordHash, passwordEncoder.encode(request.newPassword()))
                .set(Admin::getTokenVersion, tokenVersionOf(admin) + 1)
                .set(Admin::getLoginFailCount, 0)
                .set(Admin::getLockUntil, null));
        Admin latest = requireAdmin(adminId);
        AuditLogContext.snapshotAfter(toView(latest, modulesOf(latest)));
        log.info("超级管理员重置管理员密码 adminId={} operator={}", adminId, operatorAdminId);
    }

    // ===================== 内部方法 =====================

    private Admin requireAdmin(Long adminId) {
        if (adminId == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "管理员不存在");
        }
        Admin admin = adminMapper.selectById(adminId);
        if (admin == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "管理员不存在");
        }
        return admin;
    }

    private void applyStatusChange(Long operatorAdminId, Admin admin, String status) {
        String target = status.trim().toUpperCase();
        if (!STATUS_ENABLED.equals(target) && !STATUS_DISABLED.equals(target)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "管理员状态只能是 ENABLED 或 DISABLED");
        }
        if (target.equals(admin.getStatus())) {
            return;
        }
        if (STATUS_DISABLED.equals(target)) {
            if (admin.getId().equals(operatorAdminId)) {
                throw new BizException(ErrorCode.ADMIN_ACCOUNT_OPERATION_ILLEGAL, "不能停用自己");
            }
            if (Integer.valueOf(1).equals(admin.getIsSuper()) && STATUS_ENABLED.equals(admin.getStatus())) {
                Long enabledSupers = adminMapper.selectCount(new LambdaQueryWrapper<Admin>()
                        .eq(Admin::getStatus, STATUS_ENABLED)
                        .eq(Admin::getIsSuper, 1));
                if (enabledSupers == null || enabledSupers <= 1) {
                    throw new BizException(ErrorCode.ADMIN_ACCOUNT_OPERATION_ILLEGAL,
                            "不能停用最后一个启用中的超级管理员");
                }
            }
            // 停用后递增令牌版本，旧令牌立即失效
            adminMapper.update(null, new LambdaUpdateWrapper<Admin>()
                    .eq(Admin::getId, admin.getId())
                    .set(Admin::getStatus, STATUS_DISABLED)
                    .set(Admin::getTokenVersion, tokenVersionOf(admin) + 1));
        } else {
            adminMapper.update(null, new LambdaUpdateWrapper<Admin>()
                    .eq(Admin::getId, admin.getId())
                    .set(Admin::getStatus, STATUS_ENABLED));
        }
    }

    private int tokenVersionOf(Admin admin) {
        return admin.getTokenVersion() == null ? 1 : admin.getTokenVersion();
    }

    private List<String> normalizeModules(List<String> modules) {
        Set<String> valid = Arrays.stream(AdminModule.values()).map(Enum::name).collect(Collectors.toSet());
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String module : modules) {
            if (!StringUtils.hasText(module)) {
                throw new BizException(ErrorCode.PARAM_INVALID, "模块权限不能为空");
            }
            String value = module.trim().toUpperCase();
            if (!valid.contains(value)) {
                throw new BizException(ErrorCode.PARAM_INVALID, "不支持的模块权限: " + module);
            }
            normalized.add(value);
        }
        return new ArrayList<>(normalized);
    }

    private void saveModules(Long adminId, List<String> modules) {
        for (String module : modules) {
            AdminModulePermission permission = new AdminModulePermission();
            permission.setAdminId(adminId);
            permission.setModule(module);
            permissionMapper.insert(permission);
        }
    }

    private Map<Long, List<String>> modulesByAdmin(List<Long> adminIds) {
        Map<Long, List<String>> result = new HashMap<>();
        if (adminIds == null || adminIds.isEmpty()) {
            return result;
        }
        for (AdminModulePermission permission : permissionMapper.selectList(
                new LambdaQueryWrapper<AdminModulePermission>()
                        .in(AdminModulePermission::getAdminId, adminIds))) {
            result.computeIfAbsent(permission.getAdminId(), key -> new ArrayList<>()).add(permission.getModule());
        }
        return result;
    }

    private List<String> modulesOf(Admin admin) {
        if (Integer.valueOf(1).equals(admin.getIsSuper())) {
            return allModules();
        }
        return permissionMapper.selectList(new LambdaQueryWrapper<AdminModulePermission>()
                        .eq(AdminModulePermission::getAdminId, admin.getId()))
                .stream().map(AdminModulePermission::getModule).toList();
    }

    private AdminView toView(Admin admin, List<String> grantedModules) {
        boolean superAdmin = Integer.valueOf(1).equals(admin.getIsSuper());
        List<String> modules = superAdmin ? allModules()
                : (grantedModules == null ? List.of() : grantedModules);
        return new AdminView(admin.getId(), admin.getUsername(), admin.getRealName(), superAdmin,
                admin.getStatus(), modules, admin.getLastLoginTime(), admin.getLastLoginIp(),
                admin.getCreateTime());
    }
}

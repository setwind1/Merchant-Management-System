package team1.merchant.admin.service;

import team1.merchant.admin.dto.AdminCreateRequest;
import team1.merchant.admin.dto.AdminResetPasswordRequest;
import team1.merchant.admin.dto.AdminUpdateRequest;
import team1.merchant.admin.dto.AdminView;
import team1.merchant.common.api.PageResult;

import java.util.List;

/**
 * 管理员账号管理（规格 5.1：超级管理员新增管理员并分配模块权限）。
 */
public interface AdminAccountService {

    PageResult<AdminView> list(String keyword, String status, int page, int size);

    AdminView detail(Long adminId);

    AdminView create(Long operatorAdminId, AdminCreateRequest request);

    AdminView update(Long operatorAdminId, Long adminId, AdminUpdateRequest request);

    /** 启用管理员（审计动作 RESUME）。 */
    AdminView enable(Long operatorAdminId, Long adminId);

    /** 停用管理员：递增令牌版本使旧令牌失效（审计动作 STOP）。 */
    AdminView disable(Long operatorAdminId, Long adminId);

    void resetPassword(Long operatorAdminId, Long adminId, AdminResetPasswordRequest request);

    /**
     * 当前启用的模块名称全集（供前端渲染模块勾选项）。
     */
    List<String> allModules();
}

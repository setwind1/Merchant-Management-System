package team1.merchant.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理员模块权限，对应 {@code admin_module_permission}（表 14）。
 */
@Data
@TableName("admin_module_permission")
public class AdminModulePermission {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long adminId;

    /** MERCHANT_AUDIT / MERCHANT_PROFILE / ANNOUNCEMENT_TASK / INSPECTION / COMPLAINT / USER / AUDIT_LOG。 */
    private String module;

    private LocalDateTime createTime;
}

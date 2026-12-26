package team1.merchant.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理员，对应 {@code admin}（表 13）。
 */
@Data
@TableName("admin")
public class Admin {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String username;

    /** BCrypt 加盐哈希，不存明文。 */
    private String passwordHash;

    private String realName;

    /** 1-超级管理员（可新增管理员并分配权限）。 */
    private Integer isSuper;

    /** ENABLED / DISABLED。 */
    private String status;

    private Integer loginFailCount;

    private LocalDateTime lockUntil;

    private LocalDateTime lastLoginTime;

    private String lastLoginIp;

    private Integer deleted;

    /** 令牌版本：改密、停用、重置密码时 +1，使旧令牌全部失效（含当前会话）。 */
    private Integer tokenVersion;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

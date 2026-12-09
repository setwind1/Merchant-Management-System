package team1.merchant.account.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 账号实体，对应 {@code account}（表 1）。
 *
 * <p>账号层：openid 唯一，管手机号（密文 + 哈希）、账号状态与上次使用的身份。
 * 昵称头像等展示信息在 {@code user_profile}，不放在本表。</p>
 */
@Data
@TableName("account")
public class Account {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 微信 openid，账号唯一标识，仅内部使用。 */
    private String openid;

    /** 微信 unionid，仅内部匹配。 */
    private String unionid;

    /** 手机号密文（AES-256-GCM，Base64）。 */
    private String phoneCipher;

    /** 手机号 SHA-256 哈希，唯一索引与精确查询用。 */
    private String phoneHash;

    /** 手机号绑定时间。 */
    private LocalDateTime phoneBindTime;

    /** 账号状态：NORMAL / BANNED / CLOSED。 */
    private String status;

    /** 状态原因（封禁原因对用户可见）。 */
    private String statusReason;

    /** 状态变更时间。 */
    private LocalDateTime statusTime;

    /** 上次使用的身份：USER / MERCHANT。 */
    private String lastRole;

    /** 最近登录时间。 */
    private LocalDateTime lastLoginTime;

    /** 逻辑删除：0 正常，1 已删除。 */
    private Integer deleted;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

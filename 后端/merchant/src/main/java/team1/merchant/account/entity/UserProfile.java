package team1.merchant.account.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户档案实体，对应 {@code user_profile}（表 2）。
 *
 * <p>一个账号一份；手机号属账号层，不在本表（表 9 说明）。</p>
 */
@Data
@TableName("user_profile")
public class UserProfile {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long accountId;

    /** 昵称，缺省为“微信用户 + 随机四位”。 */
    private String nickname;

    /** 头像 URL，缺省为系统默认头像（前端兜底）。 */
    private String avatar;

    /** 性别：UNKNOWN / MALE / FEMALE。 */
    private String gender;

    /** 常用备注（忌口、少辣），不自动带入订单。 */
    private String commonRemark;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

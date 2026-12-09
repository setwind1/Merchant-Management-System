package team1.merchant.notify.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订阅消息授权次数，对应 {@code notify_subscribe_quota}（表 46）。
 *
 * <p>微信不提供剩余次数查询接口，只能本地记账（D-07）：前端授权成功 +1，
 * 发送前原子扣减，用户拒收置 0。</p>
 */
@Data
@TableName("notify_subscribe_quota")
public class NotifySubscribeQuota {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long accountId;

    private String templateType;

    private Integer remainCount;

    private LocalDateTime lastGrantTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

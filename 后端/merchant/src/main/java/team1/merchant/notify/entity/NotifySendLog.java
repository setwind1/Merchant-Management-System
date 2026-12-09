package team1.merchant.notify.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订阅消息发送记录，对应 {@code notify_send_log}（表 32）。
 */
@Data
@TableName("notify_send_log")
public class NotifySendLog {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long accountId;

    private String openid;

    /** 模板类型，见 NotifyConstants.TEMPLATE_*。 */
    private String templateType;

    private String templateId;

    private String pagePath;

    /** 模板参数（JSON 字符串）。 */
    private String params;

    private String bizType;

    private Long bizId;

    /** WAIT / SENT / FAILED。 */
    private String status;

    private String failReason;

    /** 重试次数，超过 3 次标记失败。 */
    private Integer retryCount;

    private LocalDateTime nextRetryTime;

    private LocalDateTime sendTime;

    private LocalDateTime createTime;
}

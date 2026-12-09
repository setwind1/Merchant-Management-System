package team1.merchant.notify.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内消息，对应 {@code message}（表 31）。
 *
 * <p>必达通道：由业务事务内同步写入，事务回滚时消息一起回滚（BR-39、D-14）。</p>
 */
@Data
@TableName("message")
public class Message {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long accountId;

    /** 接收身份：USER / MERCHANT。 */
    private String role;

    /** 消息类型，见 NotifyConstants。 */
    private String msgType;

    private String title;

    private String content;

    /** 关联对象类型：ORDER / MERCHANT / ANNOUNCEMENT / TASK / COMPLAINT / INSPECTION。 */
    private String bizType;

    private Long bizId;

    /** 0 未读 1 已读。 */
    private Integer readFlag;

    private LocalDateTime readTime;

    private LocalDateTime createTime;
}

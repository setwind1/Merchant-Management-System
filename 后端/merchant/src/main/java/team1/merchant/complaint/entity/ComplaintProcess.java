package team1.merchant.complaint.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 投诉处理流水，对应 {@code complaint_process}（表 34）。
 */
@Data
@TableName("complaint_process")
public class ComplaintProcess {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long complaintId;

    private String action;

    /** ADMIN / MERCHANT / USER / SYSTEM。 */
    private String operatorType;

    private Long operatorId;

    private String content;

    /** 附件 ID 数组（JSON 字符串）。 */
    private String attachments;

    private String fromStatus;

    private String toStatus;

    private LocalDateTime replyDeadline;

    private LocalDateTime createTime;
}

package team1.merchant.content.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 任务接收明细，对应 {@code task_receiver}（表 29）。
 *
 * <p>主表只存状态与最近审核人/时间，审核意见以最新一条 submission 为准（D-08）。</p>
 */
@Data
@TableName("task_receiver")
public class TaskReceiver {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long taskId;

    private Long merchantId;

    /** WAIT_SUBMIT / SUBMITTED / APPROVED / REJECTED。 */
    private String status;

    private Integer submitCount;

    private LocalDateTime lastSubmitTime;

    private Integer overdue;

    private LocalDateTime overdueTime;

    private Long reviewerId;

    private LocalDateTime reviewTime;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

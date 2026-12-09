package team1.merchant.content.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 任务提交记录，对应 {@code task_submission}（表 30）。
 */
@Data
@TableName("task_submission")
public class TaskSubmission {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long taskId;

    private Long receiverId;

    private Long merchantId;

    private Integer submitNo;

    private String content;

    /** 图片/文件 ID 数组（JSON 字符串）。 */
    private String fileIds;

    private LocalDateTime submitTime;

    /** PASS / REJECT / NULL（待审核）。 */
    private String reviewResult;

    private Long reviewerId;

    private String reviewOpinion;

    private LocalDateTime reviewTime;

    private LocalDateTime createTime;
}

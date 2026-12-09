package team1.merchant.inspection.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 整改任务，对应 {@code rectification}（表 40）。
 *
 * <p>复核意见以最新一条 submission 为准，本表只存状态与最近复核人/时间（D-08）。</p>
 */
@Data
@TableName("rectification")
public class Rectification {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long merchantId;

    /** INSPECTION / COMPLAINT / WARNING。 */
    private String sourceType;

    private Long sourceId;

    private String problemDesc;

    private String requirement;

    private LocalDateTime deadline;

    /** WAIT_SUBMIT / WAIT_REVIEW / CLOSED。 */
    private String status;

    private Integer submitCount;

    private Integer rejectCount;

    private LocalDateTime lastSubmitTime;

    private Long reviewerId;

    private LocalDateTime reviewTime;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

package team1.merchant.inspection.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 整改提交记录，对应 {@code rectification_submission}（表 41）。
 */
@Data
@TableName("rectification_submission")
public class RectificationSubmission {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long rectificationId;

    private Long merchantId;

    private Integer submitNo;

    private String content;

    /** 整改材料 ID 数组（JSON 字符串）。 */
    private String fileIds;

    private LocalDateTime submitTime;

    /** PASS / REJECT / NULL（待复核）。 */
    private String reviewResult;

    private Long reviewerId;

    private String reviewOpinion;

    private LocalDateTime reviewTime;

    private LocalDateTime createTime;
}

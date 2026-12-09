package team1.merchant.inspection.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 巡检记录，对应 {@code inspection_record}（表 38）。
 */
@Data
@TableName("inspection_record")
public class InspectionRecord {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long planId;

    private Long merchantId;

    private Long inspectorId;

    private LocalDateTime inspectTime;

    /** PASS / FAIL。 */
    private String result;

    private BigDecimal score;

    private String remark;

    private LocalDateTime createTime;
}

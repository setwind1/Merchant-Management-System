package team1.merchant.inspection.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 巡检计划，对应 {@code inspection_plan}（表 37）。
 *
 * <p>同一日期同一商家只能有一条计划；本表不做逻辑删除，误建直接物理删除。</p>
 */
@Data
@TableName("inspection_plan")
public class InspectionPlan {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private LocalDate planDate;

    private Long merchantId;

    private Long templateId;

    private Long inspectorId;

    private String status;

    private Integer notified;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

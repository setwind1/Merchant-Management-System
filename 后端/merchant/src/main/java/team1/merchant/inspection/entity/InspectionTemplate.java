package team1.merchant.inspection.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 巡检项模板，对应 {@code inspection_template}（表 35）。
 */
@Data
@TableName("inspection_template")
public class InspectionTemplate {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    private String remark;

    private String status;

    private Long creatorId;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

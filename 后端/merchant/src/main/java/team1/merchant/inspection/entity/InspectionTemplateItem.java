package team1.merchant.inspection.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 模板巡检项，对应 {@code inspection_template_item}（表 36）。
 */
@Data
@TableName("inspection_template_item")
public class InspectionTemplateItem {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long templateId;

    private String itemName;

    private String standard;

    private Integer sortNo;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

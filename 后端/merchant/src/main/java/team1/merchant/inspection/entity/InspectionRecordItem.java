package team1.merchant.inspection.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 巡检记录明细，对应 {@code inspection_record_item}（表 39）。
 *
 * <p>{@code itemName} 存模板项名称快照，模板后续改名不影响历史记录。</p>
 */
@Data
@TableName("inspection_record_item")
public class InspectionRecordItem {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long recordId;

    private Long templateItemId;

    private String itemName;

    /** PASS / FAIL / NA。 */
    private String result;

    private String problemDesc;

    /** 现场照片 ID 数组（JSON 字符串）。 */
    private String photoIds;

    private Integer sortNo;

    private LocalDateTime createTime;
}

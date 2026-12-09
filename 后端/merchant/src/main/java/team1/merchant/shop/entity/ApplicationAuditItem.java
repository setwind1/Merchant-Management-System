package team1.merchant.shop.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 逐项审核结论，对应 {@code application_audit_item}（表 7）。
 *
 * <p>资料项名称与分组存快照，资料项后续改名不影响历史记录（BR-30）。</p>
 */
@Data
@TableName("application_audit_item")
public class ApplicationAuditItem {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long applicationId;

    private Long merchantId;

    /** 关联 application_item.id（本期只读配置，允许为空）。 */
    private Long itemId;

    /** 资料组：SUBJECT / BUSINESS / QUALIFICATION / LOCATION。 */
    private String itemGroup;

    private String itemCode;

    private String itemName;

    /** PASS / REJECT。 */
    private String result;

    /** 审核意见，REJECT 时必填，直接展示给商家。 */
    private String opinion;

    private Integer sortNo;

    private LocalDateTime createTime;
}

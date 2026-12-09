package team1.merchant.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单变更记录，对应 {@code order_change_record}（表 24）。
 */
@Data
@TableName("order_change_record")
public class OrderChangeRecord {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    private Long merchantId;

    private Long shortageId;

    /** SHORTAGE_ACCEPT / SHORTAGE_CANCEL / CHANGE_PRODUCT。 */
    private String changeType;

    private String reason;

    private String beforeSnapshot;

    private String afterSnapshot;

    private BigDecimal beforeAmount;

    private BigDecimal afterAmount;

    private String operatorType;

    private Long operatorId;

    private LocalDateTime createTime;
}

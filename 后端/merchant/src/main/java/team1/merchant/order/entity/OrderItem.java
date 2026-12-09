package team1.merchant.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单明细，对应 {@code order_item}（表 20）。
 *
 * <p>金额、件数、制作时长聚合只统计 {@code status = NORMAL} 的行（7.7）。</p>
 */
@Data
@TableName("order_item")
public class OrderItem {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    private Long merchantId;

    private Long productId;

    private String productName;

    private BigDecimal basePrice;

    private BigDecimal optionAmount;

    private BigDecimal unitAmount;

    private Integer quantity;

    private BigDecimal itemAmount;

    /** 制作时长快照（分钟），队列聚合用。 */
    private Integer makeMinutes;

    private String remark;

    /** NORMAL / REPLACED / REMOVED。 */
    private String status;

    private LocalDateTime createTime;
}

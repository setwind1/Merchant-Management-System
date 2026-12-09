package team1.merchant.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单明细选项，对应 {@code order_item_option}（表 21）。
 */
@Data
@TableName("order_item_option")
public class OrderItemOption {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    private Long orderItemId;

    private Long groupId;

    private String groupName;

    private String groupType;

    private Long optionId;

    private String optionName;

    private BigDecimal addPrice;

    /** NORMAL / REMOVED / REPLACED。 */
    private String status;

    private LocalDateTime createTime;
}

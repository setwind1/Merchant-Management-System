package team1.merchant.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 缺料明细，对应 {@code order_shortage_item}（表 23）。
 */
@Data
@TableName("order_shortage_item")
public class OrderShortageItem {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long shortageId;

    private Long orderId;

    private Long orderItemId;

    private Long orderOptionId;

    private Long optionId;

    private String optionName;

    private Long groupId;

    private String groupName;

    /** REPLACE / REMOVE。 */
    private String handleType;

    private Long replaceOptionId;

    private String replaceOptionName;

    private BigDecimal replaceAddPrice;

    private LocalDateTime createTime;
}

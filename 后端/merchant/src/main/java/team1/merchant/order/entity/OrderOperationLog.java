package team1.merchant.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单操作日志，对应 {@code order_operation_log}（表 25）。
 */
@Data
@TableName("order_operation_log")
public class OrderOperationLog {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    private Long merchantId;

    /** USER / MERCHANT / SYSTEM / ADMIN。 */
    private String operatorType;

    private Long operatorId;

    private String action;

    private String fromStatus;

    private String toStatus;

    private String remark;

    private String ip;

    private LocalDateTime createTime;
}

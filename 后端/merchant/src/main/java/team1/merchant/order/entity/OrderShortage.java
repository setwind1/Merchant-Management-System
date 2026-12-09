package team1.merchant.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 缺料申请，对应 {@code order_shortage}（表 22）。
 *
 * <p>本表是全库唯一“双向并发”的表：用户确认与 5 分钟超时任务会同时改它，
 * 所以一律带 {@code version} 条件更新（6.3）。</p>
 */
@Data
@TableName("order_shortage")
public class OrderShortage {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    private Long merchantId;

    /** REPLACE / REMOVE / SUGGEST_CANCEL。 */
    private String handleType;

    /** WAIT_USER / ACCEPTED / CANCELLED / TIMEOUT。 */
    private String status;

    private Long initiatorAccountId;

    private LocalDateTime expireTime;

    /** ACCEPT / CANCEL / CHANGE_PRODUCT。 */
    private String userChoice;

    private LocalDateTime userChoiceTime;

    private BigDecimal beforeAmount;

    private BigDecimal afterAmount;

    private LocalDateTime finishTime;

    private String remark;

    @Version
    private Integer version;

    private LocalDateTime createTime;
}

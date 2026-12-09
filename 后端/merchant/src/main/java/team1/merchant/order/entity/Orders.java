package team1.merchant.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 订单主表，对应 {@code orders}（表 19）。
 *
 * <p>订单状态是本系统唯一的状态来源，{@code order_shortage.status} 只表流程结论（D-02）。</p>
 */
@Data
@TableName("orders")
public class Orders {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String orderNo;

    private Long merchantId;

    private Long accountId;

    private Long userProfileId;

    /** 下单时昵称快照，商家端展示用。 */
    private String userNickname;

    /** 下单时手机号密文快照，商家联系用户用。 */
    private String contactPhoneCipher;

    /** 营业日（以商家开始营业时间为界，不是自然日）。 */
    private LocalDate bizDate;

    private String pickupNo;

    /** ONLINE-线上单 INSTORE-到店单。 */
    private String orderType;

    private String status;

    private BigDecimal totalAmount;

    private Integer itemCount;

    private String remark;

    /** 下单幂等令牌，与 account_id 组成唯一索引。 */
    private String requestId;

    private LocalDateTime acceptTime;

    private LocalDateTime makeDoneTime;

    private LocalDateTime pickupTime;

    private LocalDateTime cancelTime;

    private String cancelSide;

    private String cancelType;

    private String cancelReason;

    private String cancelApplyStatus;

    private String cancelApplyReason;

    private LocalDateTime cancelApplyTime;

    private String cancelRefuseReason;

    private Integer timeoutUnaccepted;

    private Integer timeoutNotPicked;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

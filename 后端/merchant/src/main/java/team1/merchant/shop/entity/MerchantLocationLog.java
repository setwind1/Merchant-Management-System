package team1.merchant.shop.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 定位变更记录，对应 {@code merchant_location_log}（表 9）。
 *
 * <p>每次修改记录新老坐标与来源，管理端修正位置必须填原因（5.3）。</p>
 */
@Data
@TableName("merchant_location_log")
public class MerchantLocationLog {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long merchantId;

    private BigDecimal oldLng;

    private BigDecimal oldLat;

    private String oldAddress;

    private BigDecimal newLng;

    private BigDecimal newLat;

    private String newAddress;

    /** SELF-商家自主更新 ADMIN-管理员修正。 */
    private String source;

    /** 管理员修正原因。 */
    private String reason;

    private Long operatorAccountId;

    private LocalDateTime changeTime;

    private LocalDateTime createTime;
}

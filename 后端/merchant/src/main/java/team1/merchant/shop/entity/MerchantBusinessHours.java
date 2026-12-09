package team1.merchant.shop.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 营业时段，对应 {@code merchant_business_hours}（表 10）。
 *
 * <p>按周设置，一天可多时段；{@code startTime > endTime} 表示跨零点（例如 22:00—次日 02:00）。</p>
 */
@Data
@TableName("merchant_business_hours")
public class MerchantBusinessHours {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long merchantId;

    /** 1-周一 … 7-周日。 */
    private Integer weekday;

    private LocalTime startTime;

    private LocalTime endTime;

    private Integer enabled;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

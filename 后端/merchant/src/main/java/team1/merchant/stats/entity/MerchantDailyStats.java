package team1.merchant.stats.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 商家营业日汇总，对应 {@code merchant_daily_stats}（表 42）。
 *
 * <p>历史统计只读这张表，不回扫订单（D-12）；唯一键 (merchant_id, stat_date) 保证可重复执行。</p>
 */
@Data
@TableName("merchant_daily_stats")
public class MerchantDailyStats {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long merchantId;

    /** 统计日期（按订单完成时间归档，BR-23）。 */
    private LocalDate statDate;

    private Integer orderCount;

    private Integer cancelCount;

    private BigDecimal amount;

    private BigDecimal avgOrderAmount;

    private Integer shortageCount;

    private Integer avgMakeSeconds;

    private Integer avgWaitSeconds;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

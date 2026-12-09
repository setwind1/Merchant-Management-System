package team1.merchant.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 取餐号发号器，对应 {@code merchant_daily_seq}（表 12）。
 */
@Data
@TableName("merchant_daily_seq")
public class MerchantDailySeq {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long merchantId;

    private LocalDate bizDate;

    private String prefix;

    private Integer currentSeq;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

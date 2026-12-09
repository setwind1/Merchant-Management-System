package team1.merchant.shop.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商家信息变更记录，对应 {@code merchant_change_log}（表 8）。
 *
 * <p>字段级留痕、只追加；4.11 要求即时生效不审核，变更记录用于纠纷追溯。</p>
 */
@Data
@TableName("merchant_change_log")
public class MerchantChangeLog {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long merchantId;

    /** 变更字段名（Java 字段名）。 */
    private String changeField;

    /** 变更项中文名。 */
    private String fieldLabel;

    private String oldValue;

    private String newValue;

    private Long operatorAccountId;

    /** MERCHANT / ADMIN。 */
    private String operatorRole;

    private LocalDateTime changeTime;

    private LocalDateTime createTime;
}

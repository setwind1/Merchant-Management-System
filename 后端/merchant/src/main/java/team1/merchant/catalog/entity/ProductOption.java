package team1.merchant.catalog.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 选项，对应 {@code product_option}（表 18）。
 */
@Data
@TableName("product_option")
public class ProductOption {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long groupId;

    private Long productId;

    private Long merchantId;

    private String name;

    /** 加价金额，可为 0，不可为负。 */
    private BigDecimal addPrice;

    /** “今日缺料”的营业日，NULL 表示不缺料；营业日切换后失效。 */
    private LocalDate shortageDate;

    private Integer sortNo;

    /** ENABLED / DISABLED（被历史订单引用的选项只停用不删除）。 */
    private String status;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

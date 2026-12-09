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
 * 商品，对应 {@code product}（表 16）。
 *
 * <p>自动售空不落库，由必选组缺料实时推导（7.5）；本表只记商家手动售空的营业日。</p>
 */
@Data
@TableName("product")
public class Product {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long merchantId;

    private Long categoryId;

    private String name;

    private String imageUrl;

    /** 累计销量：订单完成时累加，不在菜单接口实时聚合。 */
    private Integer salesCount;

    private String description;

    /** 基础价（不含任何选项加价）。 */
    private BigDecimal basePrice;

    /** 制作时长（分钟），用于队列与预计等待。 */
    private Integer makeMinutes;

    private Integer sortNo;

    /** 上架状态：1-上架 0-下架。 */
    private Integer onShelf;

    /** 手动“今日售空”的营业日，NULL 表示未售空；营业日切换后自动失效。 */
    private LocalDate soldOutDate;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

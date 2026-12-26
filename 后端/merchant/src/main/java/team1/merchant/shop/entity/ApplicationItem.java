package team1.merchant.shop.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 入驻资料项定义，对应 {@code application_item}（表 5）。
 *
 * <p>本期只读配置，由开发/数据库维护（启动初始化器补齐种子数据），管理端不提供维护界面。
 * 资料项编码 {@code itemCode} 与申请快照字段、资质类型固定对应，见 {@code ApplicationItemInitializer}。</p>
 */
@Data
@TableName("application_item")
public class ApplicationItem {

    @TableId(type = IdType.INPUT)
    private Long id;

    /** 资料组：SUBJECT / BUSINESS / QUALIFICATION / LOCATION。 */
    private String itemGroup;

    /** 资料项编码，程序内唯一标识，固定不变。 */
    private String itemCode;

    private String itemName;

    /** 值类型：TEXT / DATE / FILE / PHONE / ID_CARD。 */
    private String valueType;

    /** 是否必填：1 是 0 否。 */
    private Integer required;

    /** 文本最大长度，非文本项为空。 */
    private Integer maxLength;

    /** 组内排序。 */
    private Integer sortNo;

    /** 是否启用：1 启用 0 停用。 */
    private Integer enabled;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

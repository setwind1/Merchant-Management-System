package team1.merchant.catalog.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 选项组，对应 {@code option_group}（表 17）。
 */
@Data
@TableName("option_group")
public class OptionGroup {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long productId;

    private Long merchantId;

    private String name;

    /** SINGLE / MULTI。 */
    private String groupType;

    /** 是否必选：1-必选 0-可选。 */
    private Integer required;

    /** 最少选几项，仅多选组使用。 */
    private Integer minSelect;

    /** 最多选几项，0 表示不限。 */
    private Integer maxSelect;

    private Integer sortNo;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

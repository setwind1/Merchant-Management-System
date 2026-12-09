package team1.merchant.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通用字典，对应 {@code sys_dict}（表 45）。本期只读，由开发维护。
 */
@Data
@TableName("sys_dict")
public class SysDict {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** MERCHANT_CATEGORY / BUSINESS_AREA。 */
    private String dictType;

    private String dictCode;

    private String dictLabel;

    private String parentCode;

    private Integer sortNo;

    private String status;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

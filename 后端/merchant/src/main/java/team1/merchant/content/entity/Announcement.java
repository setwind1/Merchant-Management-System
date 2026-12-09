package team1.merchant.content.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 公告，对应 {@code announcement}（表 26）。
 */
@Data
@TableName("announcement")
public class Announcement {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String title;

    private String content;

    /** ALL / MERCHANT / CATEGORY。 */
    private String scopeType;

    /** 范围值（JSON 字符串）：商家 ID 数组或品类编码数组。 */
    private String scopeValue;

    private Integer needReceipt;

    /** NOW / SCHEDULED。 */
    private String publishType;

    private LocalDateTime publishTime;

    private LocalDateTime expireTime;

    /** DRAFT / SCHEDULED / PUBLISHED / WITHDRAWN。 */
    private String status;

    private Long publisherId;

    private LocalDateTime withdrawTime;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

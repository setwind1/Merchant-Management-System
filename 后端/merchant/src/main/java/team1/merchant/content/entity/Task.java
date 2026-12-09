package team1.merchant.content.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 任务，对应 {@code task}（表 28）。
 */
@Data
@TableName("task")
public class Task {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String title;

    private String requirement;

    /** 需提交材料类型，多个用逗号分隔：TEXT / IMAGE / FILE。 */
    private String materialType;

    private String scopeType;

    private String scopeValue;

    private LocalDateTime deadline;

    /** DRAFT / PUBLISHED / CLOSED。 */
    private String status;

    private LocalDateTime publishTime;

    private Long publisherId;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

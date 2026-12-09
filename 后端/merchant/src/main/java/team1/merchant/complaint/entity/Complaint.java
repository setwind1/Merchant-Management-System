package team1.merchant.complaint.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 投诉，对应 {@code complaint}（表 33）。
 *
 * <p>主表存当前结论（责任认定、处理措施、处理说明），过程流水在 {@code complaint_process}，
 * 每次改主表必须同事务插一条流水（7.9）。</p>
 */
@Data
@TableName("complaint")
public class Complaint {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String complaintNo;

    private Long accountId;

    private Long merchantId;

    private Long orderId;

    /** ORDER / MERCHANT / FEEDBACK。 */
    private String source;

    /** FOOD_QUALITY / MISSING_ITEM / SERVICE / FAKE_LOCATION / HYGIENE / OTHER。 */
    private String type;

    private String content;

    /** 图片 ID 数组（JSON 字符串）。 */
    private String images;

    private String contactPhone;

    private String status;

    private LocalDateTime acceptDeadline;

    private LocalDateTime handleDeadline;

    private LocalDateTime acceptTime;

    private Long acceptorId;

    private LocalDateTime merchantReplyDeadline;

    private LocalDateTime merchantReplyTime;

    /** MERCHANT / USER / BOTH / UNKNOWN。 */
    private String responsibility;

    /** NONE / WARNING / RECTIFY / DISABLE。 */
    private String measure;

    private String handleOpinion;

    private LocalDateTime handleTime;

    private Long handlerId;

    private Integer upgraded;

    private Integer reopenCount;

    private Integer appealCount;

    private LocalDateTime appealDeadline;

    private LocalDateTime userConfirmTime;

    private LocalDateTime closeTime;

    private String closeType;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

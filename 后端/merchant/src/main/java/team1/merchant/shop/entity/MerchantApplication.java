package team1.merchant.shop.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 入驻申请版本，对应 {@code merchant_application}（表 6）。
 *
 * <p>每次提交一份快照、一个版本号，永久保留（2.3.1、4.1.4、5.2.3）。</p>
 */
@Data
@TableName("merchant_application")
public class MerchantApplication {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long merchantId;

    /** 提交版本号，从 1 开始递增。 */
    private Integer submitVersion;

    /** 整份入驻资料快照（JSON 字符串）。 */
    private String snapshot;

    /** WAIT_AUDIT / APPROVED / REJECTED（本次提交的结论）。 */
    private String status;

    private LocalDateTime submitTime;

    private LocalDateTime auditTime;

    /** 审核人 admin.id。 */
    private Long auditorId;

    private String auditOpinion;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

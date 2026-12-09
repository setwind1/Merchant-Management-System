package team1.merchant.shop.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 商家资质，对应 {@code merchant_qualification}（表 4）。
 *
 * <p>从入驻申请快照中独立出来，因为“到期前 30 天提醒”需要一个稳定的当前有效期，
 * 而申请快照是历史版本。</p>
 */
@Data
@TableName("merchant_qualification")
public class MerchantQualification {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long merchantId;

    /** ID_CARD_FRONT / ID_CARD_BACK / HEALTH_CERT / FOOD_LICENSE / SMALL_STALL_FILING。 */
    private String qualType;

    /** 私有文件只存 upload_file.id，不存公开路径（D-09）。 */
    private Long fileId;

    private String certNo;

    /** 有效期至，到期前 30 天提醒（4.11）。 */
    private LocalDate expireDate;

    /** VALID / EXPIRED。 */
    private String status;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

package team1.merchant.shop.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 摊位小程序码，对应 {@code merchant_qrcode}（表 11）。
 *
 * <p>scene 必须带“商家短 ID + 码版本”，否则新旧两码 scene 相同，
 * “重新生成后旧码立即失效”（BR-27）无法实现。</p>
 */
@Data
@TableName("merchant_qrcode")
public class MerchantQrcode {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long merchantId;

    /** 小程序码 scene 参数，长度 ≤32。 */
    private String sceneCode;

    /** DAY / SEVEN_DAYS / LONG_TERM。 */
    private String expireType;

    /** 失效时间，长期码为空。 */
    private LocalDateTime expireTime;

    /** VALID / INVALID。 */
    private String status;

    private LocalDateTime invalidTime;

    private String imageUrl;

    /** 签名，扫码时校验，防止篡改或伪造。 */
    private String sign;

    private Long creatorAccountId;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

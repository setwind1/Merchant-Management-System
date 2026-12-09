package team1.merchant.shop.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 商家档案，对应 {@code merchant_profile}（表 3）。
 *
 * <p>本表整体归 shop 模块写（决策 D-01）：档案字段、营业状态、位置、接单参数同源，
 * 不拆给 account 模块，避免同表双写。</p>
 */
@Data
@TableName("merchant_profile")
public class MerchantProfile {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属账号，一个账号只对应一个商家档案。 */
    private Long accountId;

    private String shopName;

    private String avatar;

    /** 主营品类，引用 sys_dict。 */
    private String categoryCode;

    /** 经营区域，引用 sys_dict。 */
    private String areaCode;

    private String intro;

    private String operatorName;

    /** 经营者身份证号密文（AES-256-GCM）。 */
    private String idCardCipher;

    /** 对外联系电话（公开经营信息，明文，可一键拨号）。 */
    private String contactPhone;

    private BigDecimal locationLng;

    private BigDecimal locationLat;

    private String locationAddress;

    /** 摊位明显标识，例如“红色遮阳棚，近地铁口”。 */
    private String stallMark;

    /** 位置最后更新时间：超 2 小时标注、超 6 小时置底（BR-25）。 */
    private LocalDateTime locationUpdateTime;

    /** 六态：WAIT_AUDIT / REJECTED / RESTING / OPEN / PAUSED / DISABLED。 */
    private String status;

    /** 状态原因（停用原因对商家可见）。 */
    private String statusReason;

    private LocalDateTime statusTime;

    /** 审核通过时间。 */
    private LocalDateTime auditPassTime;

    /** 最近一次开始营业时间：当日出摊凭证，也是营业日判定的依据。 */
    private LocalDateTime openBusinessTime;

    /** 同时制作订单数 P（默认 1）。 */
    private Integer parallelCount;

    /** 缓冲时间 B（分钟，默认 3）。 */
    private Integer bufferMinutes;

    /** 语音播报开关，独立于接单状态（BR-28）。 */
    private Integer voiceEnabled;

    private LocalTime quietStart;

    private LocalTime quietEnd;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

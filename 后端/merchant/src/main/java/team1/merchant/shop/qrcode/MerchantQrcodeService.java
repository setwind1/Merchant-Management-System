package team1.merchant.shop.qrcode;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.properties.JwtProperties;
import team1.merchant.common.util.GeoUtils;
import team1.merchant.shop.dto.QrcodeView;
import team1.merchant.shop.dto.ScanResultView;
import team1.merchant.shop.entity.MerchantProfile;
import team1.merchant.shop.entity.MerchantQrcode;
import team1.merchant.shop.mapper.MerchantQrcodeMapper;
import team1.merchant.shop.service.ShopProfileService;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HexFormat;
import java.util.UUID;

/**
 * 摊位小程序码服务（4.7、BR-26、BR-27）。
 *
 * <p>scene 由“商家 ID + 随机后缀”组成（≤32 字符），保证新旧两码 scene 不同——
 * 否则“重新生成后旧码立即失效”无法实现。sign 为 HMAC-SHA256，扫码时校验。</p>
 *
 * <p>真实的小程序码图片需要调用微信 getUnlimited 接口，本期返回 null（Mock），
 * 校验链路已完整可用。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MerchantQrcodeService {

    public static final String EXPIRE_DAY = "DAY";
    public static final String EXPIRE_SEVEN_DAYS = "SEVEN_DAYS";
    public static final String EXPIRE_LONG_TERM = "LONG_TERM";

    private static final String STATUS_VALID = "VALID";
    private static final String STATUS_INVALID = "INVALID";
    /** 扫码校验半径（米），定位误差 50–100 米，取 500 留容差（6.6）。 */
    private static final double SCAN_RADIUS_METERS = 500D;
    private static final int SCENE_RANDOM_LENGTH = 8;

    private final MerchantQrcodeMapper merchantQrcodeMapper;
    private final ShopProfileService shopProfileService;
    private final JwtProperties jwtProperties;

    @Transactional(rollbackFor = Exception.class)
    public QrcodeView generate(Long merchantId, Long creatorAccountId, String expireType) {
        shopProfileService.requireByMerchantId(merchantId);
        String type = normalizeExpireType(expireType);
        LocalDateTime now = LocalDateTime.now();

        // 重新生成后旧码立即失效（BR-27）
        merchantQrcodeMapper.update(null, new LambdaUpdateWrapper<MerchantQrcode>()
                .eq(MerchantQrcode::getMerchantId, merchantId)
                .eq(MerchantQrcode::getStatus, STATUS_VALID)
                .set(MerchantQrcode::getStatus, STATUS_INVALID)
                .set(MerchantQrcode::getInvalidTime, now));

        String scene = buildScene(merchantId);
        MerchantQrcode qrcode = new MerchantQrcode();
        qrcode.setMerchantId(merchantId);
        qrcode.setSceneCode(scene);
        qrcode.setSign(sign(scene));
        qrcode.setExpireType(type);
        qrcode.setExpireTime(expireTime(type, now));
        qrcode.setStatus(STATUS_VALID);
        qrcode.setCreatorAccountId(creatorAccountId);
        merchantQrcodeMapper.insert(qrcode);
        log.info("生成摊位码 merchantId={} scene={} type={}", merchantId, scene, type);
        return toView(qrcode);
    }

    public QrcodeView current(Long merchantId) {
        MerchantQrcode qrcode = merchantQrcodeMapper.selectOne(new LambdaQueryWrapper<MerchantQrcode>()
                .eq(MerchantQrcode::getMerchantId, merchantId)
                .eq(MerchantQrcode::getStatus, STATUS_VALID)
                .orderByDesc(MerchantQrcode::getCreateTime)
                .last("limit 1"));
        if (qrcode == null || expired(qrcode)) {
            return null;
        }
        return toView(qrcode);
    }

    @Transactional(rollbackFor = Exception.class)
    public void invalidateAll(Long merchantId) {
        merchantQrcodeMapper.update(null, new LambdaUpdateWrapper<MerchantQrcode>()
                .eq(MerchantQrcode::getMerchantId, merchantId)
                .eq(MerchantQrcode::getStatus, STATUS_VALID)
                .set(MerchantQrcode::getStatus, STATUS_INVALID)
                .set(MerchantQrcode::getInvalidTime, LocalDateTime.now()));
    }

    /**
     * 扫码校验：签名、有效期、状态；不通过统一返回 30007，不泄露具体原因。
     *
     * @return 商家 ID
     */
    public Long verify(String scene, String sign) {
        if (scene == null || sign == null || scene.isBlank()) {
            throw new BizException(ErrorCode.QRCODE_INVALID);
        }
        MerchantQrcode qrcode = merchantQrcodeMapper.selectOne(new LambdaQueryWrapper<MerchantQrcode>()
                .eq(MerchantQrcode::getSceneCode, scene)
                .last("limit 1"));
        if (qrcode == null || !STATUS_VALID.equals(qrcode.getStatus())
                || expired(qrcode) || !sign(scene).equalsIgnoreCase(sign)) {
            throw new BizException(ErrorCode.QRCODE_INVALID);
        }
        return qrcode.getMerchantId();
    }

    /**
     * 扫码结果：返回商家与是否在 500 米内（BR-26），不在范围内由前端引导为线上单。
     */
    public ScanResultView scan(String scene, String sign, Double lng, Double lat) {
        Long merchantId = verify(scene, sign);
        MerchantProfile profile = shopProfileService.requireByMerchantId(merchantId);
        Double distance = null;
        boolean within = false;
        if (lng != null && lat != null && profile.getLocationLat() != null && profile.getLocationLng() != null) {
            distance = GeoUtils.distanceMeters(lat, lng,
                    profile.getLocationLat().doubleValue(), profile.getLocationLng().doubleValue());
            within = distance <= SCAN_RADIUS_METERS;
        }
        String message = within ? "扫码成功，可在摊位附近下单" : "请到摊位附近扫码，或按普通线上单下单";
        return new ScanResultView(merchantId, profile.getShopName(), within, distance, message);
    }

    /**
     * 是否在扫码范围内（下单时二次校验）。
     */
    public boolean isWithinRange(Long merchantId, Double lng, Double lat) {
        if (lng == null || lat == null) {
            return false;
        }
        MerchantProfile profile = shopProfileService.requireByMerchantId(merchantId);
        if (profile.getLocationLat() == null || profile.getLocationLng() == null) {
            return false;
        }
        return GeoUtils.distanceMeters(lat, lng,
                profile.getLocationLat().doubleValue(), profile.getLocationLng().doubleValue())
                <= SCAN_RADIUS_METERS;
    }

    // ===================== 内部方法 =====================

    private String normalizeExpireType(String expireType) {
        String type = expireType == null ? EXPIRE_DAY : expireType.trim().toUpperCase();
        return switch (type) {
            case EXPIRE_DAY, EXPIRE_SEVEN_DAYS, EXPIRE_LONG_TERM -> type;
            default -> throw new BizException(ErrorCode.PARAM_INVALID,
                    "有效期只能是 DAY / SEVEN_DAYS / LONG_TERM");
        };
    }

    private String buildScene(Long merchantId) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, SCENE_RANDOM_LENGTH);
        return merchantId + "-" + suffix;
    }

    private LocalDateTime expireTime(String type, LocalDateTime now) {
        return switch (type) {
            case EXPIRE_DAY -> now.toLocalDate().atTime(LocalTime.MAX);
            case EXPIRE_SEVEN_DAYS -> now.plusDays(7);
            default -> null;
        };
    }

    private boolean expired(MerchantQrcode qrcode) {
        return qrcode.getExpireTime() != null && qrcode.getExpireTime().isBefore(LocalDateTime.now());
    }

    private String sign(String scene) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                    jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(scene.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new BizException(ErrorCode.SYSTEM_BUSY, "二维码签名失败");
        }
    }

    private QrcodeView toView(MerchantQrcode qrcode) {
        return new QrcodeView(
                qrcode.getId(),
                qrcode.getSceneCode(),
                qrcode.getSign(),
                qrcode.getExpireType(),
                qrcode.getExpireTime(),
                qrcode.getImageUrl(),
                qrcode.getStatus());
    }
}

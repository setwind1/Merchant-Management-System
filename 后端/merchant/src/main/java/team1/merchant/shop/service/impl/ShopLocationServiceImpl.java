package team1.merchant.shop.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.shop.dto.UpdateLocationRequest;
import team1.merchant.shop.entity.MerchantLocationLog;
import team1.merchant.shop.entity.MerchantProfile;
import team1.merchant.shop.mapper.MerchantLocationLogMapper;
import team1.merchant.shop.mapper.MerchantProfileMapper;
import team1.merchant.shop.service.ShopLocationService;
import team1.merchant.shop.service.ShopProfileService;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 位置服务实现。
 *
 * <p>限频用 {@code location_update_time} 判断，不额外占用 Redis：位置更新频率本来就低，
 * 且这个字段同时要用于用户端的“位置更新于 X 分钟前”展示（BR-25）。</p>
 */
@Service
@RequiredArgsConstructor
public class ShopLocationServiceImpl implements ShopLocationService {

    private static final Duration MIN_UPDATE_INTERVAL = Duration.ofMinutes(10);
    private static final String SOURCE_SELF = "SELF";
    private static final String SOURCE_ADMIN = "ADMIN";

    private final ShopProfileService shopProfileService;
    private final MerchantProfileMapper merchantProfileMapper;
    private final MerchantLocationLogMapper merchantLocationLogMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateByMerchant(Long merchantId, Long operatorAccountId, UpdateLocationRequest request) {
        MerchantProfile profile = shopProfileService.requireByMerchantId(merchantId);
        LocalDateTime lastUpdate = profile.getLocationUpdateTime();
        if (lastUpdate != null && lastUpdate.plus(MIN_UPDATE_INTERVAL).isAfter(LocalDateTime.now())) {
            throw new BizException(ErrorCode.LOCATION_TOO_FREQUENT);
        }
        applyLocation(profile, request, SOURCE_SELF, null, operatorAccountId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void correctByAdmin(Long merchantId, Long adminId, UpdateLocationRequest request, String reason) {
        if (!StringUtils.hasText(reason)) {
            throw new BizException(ErrorCode.REASON_REQUIRED);
        }
        MerchantProfile profile = shopProfileService.requireByMerchantId(merchantId);
        applyLocation(profile, request, SOURCE_ADMIN, reason, null);
    }

    private void applyLocation(MerchantProfile profile, UpdateLocationRequest request, String source,
                               String reason, Long operatorAccountId) {
        MerchantLocationLog changeLog = new MerchantLocationLog();
        changeLog.setMerchantId(profile.getId());
        changeLog.setOldLng(profile.getLocationLng());
        changeLog.setOldLat(profile.getLocationLat());
        changeLog.setOldAddress(profile.getLocationAddress());
        changeLog.setNewLng(request.lng());
        changeLog.setNewLat(request.lat());
        changeLog.setNewAddress(request.address());
        changeLog.setSource(source);
        changeLog.setReason(reason);
        changeLog.setOperatorAccountId(operatorAccountId);
        changeLog.setChangeTime(LocalDateTime.now());
        merchantLocationLogMapper.insert(changeLog);

        merchantProfileMapper.update(null, new LambdaUpdateWrapper<MerchantProfile>()
                .eq(MerchantProfile::getId, profile.getId())
                .set(MerchantProfile::getLocationLng, request.lng())
                .set(MerchantProfile::getLocationLat, request.lat())
                .set(MerchantProfile::getLocationAddress, request.address())
                .set(MerchantProfile::getStallMark, request.stallMark())
                .set(MerchantProfile::getLocationUpdateTime, LocalDateTime.now()));
    }
}

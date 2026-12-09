package team1.merchant.shop.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.port.MerchantQueuePort;
import team1.merchant.shop.dto.MerchantCardResponse;
import team1.merchant.shop.dto.MerchantDetailResponse;
import team1.merchant.shop.dto.MerchantQuery;
import team1.merchant.shop.dto.ScanResultView;
import team1.merchant.shop.entity.MerchantProfile;
import team1.merchant.shop.enums.MerchantStatus;
import team1.merchant.shop.mapper.MerchantProfileMapper;
import team1.merchant.shop.qrcode.MerchantQrcodeService;
import team1.merchant.shop.service.ShopBrowseService;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 用户端商家浏览实现。
 *
 * <p>规模是 50 家商家（技术设计 11.1），列表在内存里算距离与排序完全够用，
 * 也避免把“距离最近”“最新出摊”拆成两套 SQL。位置时效按 BR-25：超过 2 小时标注、
 * 超过 6 小时置底。</p>
 */
@Service
@RequiredArgsConstructor
public class ShopBrowseServiceImpl implements ShopBrowseService {

    private static final Duration STALE_AFTER = Duration.ofHours(2);
    private static final Duration OUTDATED_AFTER = Duration.ofHours(6);
    private static final double EARTH_RADIUS_METERS = 6_371_000D;
    private static final int DEFAULT_SIZE = 10;
    private static final int MAX_SIZE = 100;

    private final MerchantProfileMapper merchantProfileMapper;
    private final MerchantQueuePort merchantQueuePort;
    private final MerchantQrcodeService merchantQrcodeService;

    @Override
    public PageResult<MerchantCardResponse> list(MerchantQuery query) {
        List<MerchantProfile> profiles = merchantProfileMapper.selectList(new LambdaQueryWrapper<MerchantProfile>()
                .in(MerchantProfile::getStatus,
                        MerchantStatus.RESTING.name(), MerchantStatus.OPEN.name(), MerchantStatus.PAUSED.name())
                .like(StringUtils.hasText(query.keyword()), MerchantProfile::getShopName, query.keyword())
                .eq(StringUtils.hasText(query.categoryCode()), MerchantProfile::getCategoryCode, query.categoryCode())
                .eq(StringUtils.hasText(query.areaCode()), MerchantProfile::getAreaCode, query.areaCode()));

        boolean located = query.lng() != null && query.lat() != null;
        LocalDateTime now = LocalDateTime.now();
        List<Candidate> candidates = new ArrayList<>(profiles.size());
        for (MerchantProfile profile : profiles) {
            Double distance = null;
            if (located) {
                distance = distanceMeters(query.lat(), query.lng(),
                        profile.getLocationLat() == null ? null : profile.getLocationLat().doubleValue(),
                        profile.getLocationLng() == null ? null : profile.getLocationLng().doubleValue());
            }
            if (query.radiusMeters() != null && distance != null && distance > query.radiusMeters()) {
                continue;
            }
            candidates.add(new Candidate(profile, distance, isOutdated(profile, now)));
        }

        candidates.sort(buildComparator(query.sort()));

        int page = Math.max(1, query.page());
        int size = query.size() <= 0 ? DEFAULT_SIZE : Math.min(query.size(), MAX_SIZE);
        int from = Math.min((page - 1) * size, candidates.size());
        int to = Math.min(from + size, candidates.size());

        List<MerchantCardResponse> cards = candidates.subList(from, to).stream()
                .map(candidate -> toCard(candidate, now))
                .toList();
        return PageResult.of(cards, candidates.size(), page, size);
    }

    @Override
    public MerchantDetailResponse detail(Long merchantId, Double lng, Double lat) {
        MerchantProfile profile = merchantProfileMapper.selectById(merchantId);
        if (profile == null || !MerchantStatus.of(profile.getStatus()).isVisibleToUser()) {
            // BR-01、BR-03：未过审与被停用对用户一律“不存在”，不泄露状态
            throw new BizException(ErrorCode.MERCHANT_NOT_FOUND);
        }
        Double distance = null;
        if (lng != null && lat != null && profile.getLocationLng() != null && profile.getLocationLat() != null) {
            distance = distanceMeters(lat, lng,
                    profile.getLocationLat().doubleValue(), profile.getLocationLng().doubleValue());
        }
        MerchantQueuePort.QueueSnapshot queue = merchantQueuePort.snapshot(merchantId);
        return new MerchantDetailResponse(
                profile.getId(),
                profile.getShopName(),
                profile.getAvatar(),
                profile.getCategoryCode(),
                profile.getAreaCode(),
                profile.getStatus(),
                profile.getIntro(),
                profile.getContactPhone(),
                profile.getLocationAddress(),
                profile.getLocationLng(),
                profile.getLocationLat(),
                profile.getStallMark(),
                profile.getLocationUpdateTime(),
                isStale(profile, LocalDateTime.now()),
                distance,
                queue.onlineCount(),
                queue.waitMinutes(),
                queue.estimatedPickupTime());
    }

    // ===================== 内部方法 =====================

    private Comparator<Candidate> buildComparator(String sort) {
        // BR-25：超过 6 小时未更新位置的商家置底，其次营业中优先
        Comparator<Candidate> base = Comparator
                .comparing(Candidate::outdated)
                .thenComparing(candidate -> !MerchantStatus.OPEN.name().equals(candidate.profile().getStatus()));
        if ("newest".equalsIgnoreCase(sort)) {
            return base.thenComparing(candidate -> candidate.profile().getOpenBusinessTime(),
                    Comparator.nullsLast(Comparator.reverseOrder()));
        }
        if ("queue".equalsIgnoreCase(sort)) {
            // 队列排序依赖 order 模块（第 3 步后续），暂以距离代替，避免返回误导性的顺序
            return base.thenComparing(Candidate::distance, Comparator.nullsLast(Comparator.naturalOrder()));
        }
        return base.thenComparing(Candidate::distance, Comparator.nullsLast(Comparator.naturalOrder()));
    }

    private MerchantCardResponse toCard(Candidate candidate, LocalDateTime now) {
        MerchantProfile profile = candidate.profile();
        MerchantQueuePort.QueueSnapshot queue = merchantQueuePort.snapshot(profile.getId());
        return new MerchantCardResponse(
                profile.getId(),
                profile.getShopName(),
                profile.getAvatar(),
                profile.getCategoryCode(),
                profile.getAreaCode(),
                profile.getStatus(),
                profile.getIntro(),
                candidate.distance(),
                profile.getLocationUpdateTime(),
                isStale(profile, now),
                candidate.outdated(),
                queue.onlineCount(),
                queue.waitMinutes());
    }

    @Override
    public ScanResultView scan(String scene, String sign, Double lng, Double lat) {
        return merchantQrcodeService.scan(scene, sign, lng, lat);
    }

    private boolean isStale(MerchantProfile profile, LocalDateTime now) {
        return profile.getLocationUpdateTime() != null
                && profile.getLocationUpdateTime().plus(STALE_AFTER).isBefore(now);
    }

    private boolean isOutdated(MerchantProfile profile, LocalDateTime now) {
        return profile.getLocationUpdateTime() == null
                || profile.getLocationUpdateTime().plus(OUTDATED_AFTER).isBefore(now);
    }

    /**
     * Haversine 公式，返回米；坐标缺失返回 {@code null}。
     */
    private Double distanceMeters(double userLat, double userLng, Double merchantLat, Double merchantLng) {
        if (merchantLat == null || merchantLng == null) {
            return null;
        }
        double lat1 = Math.toRadians(userLat);
        double lat2 = Math.toRadians(merchantLat);
        double deltaLat = Math.toRadians(merchantLat - userLat);
        double deltaLng = Math.toRadians(merchantLng - userLng);
        double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(deltaLng / 2) * Math.sin(deltaLng / 2);
        return 2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(a));
    }

    private record Candidate(MerchantProfile profile, Double distance, boolean outdated) {
    }
}

package team1.merchant.shop.dto;

import java.time.LocalDateTime;

/**
 * 用户端商家卡片（3.2.2）。
 *
 * <p>队列相关字段（前方单数、预计等待）由 order 模块在第 3 步后续补充，
 * 本轮先返回位置与状态信息。</p>
 *
 * @param id                  商家 ID
 * @param shopName            摊车名称
 * @param avatar              头像
 * @param categoryCode        主营品类编码
 * @param areaCode            经营区域编码
 * @param status              商家六态
 * @param intro               简介
 * @param distanceMeters      距离（米），未传用户坐标时为 null
 * @param locationUpdateTime  位置最后更新时间
 * @param locationStale       位置是否超过 2 小时未更新（BR-25）
 * @param locationOutdated    是否超过 6 小时未更新，需要置底（BR-25）
 */
public record MerchantCardResponse(
        Long id,
        String shopName,
        String avatar,
        String categoryCode,
        String areaCode,
        String status,
        String intro,
        Double distanceMeters,
        LocalDateTime locationUpdateTime,
        boolean locationStale,
        boolean locationOutdated,
        Integer queueCount,
        Integer waitMinutes
) {
}

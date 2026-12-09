package team1.merchant.shop.dto;

/**
 * 用户端商家列表查询条件（3.2.2、3.2.3、3.2.4）。
 *
 * @param keyword      商家名称模糊搜索，null 表示不筛选
 * @param categoryCode 主营品类
 * @param areaCode     经营区域
 * @param lng          用户经度，null 表示未授权定位（不显示距离）
 * @param lat          用户纬度
 * @param radiusMeters 距离范围（米），null 表示不限制
 * @param sort         排序：distance-距离最近 / queue-排队最少（第 3 步后实现）/ newest-最新出摊
 * @param page         页码，从 1 开始
 * @param size         每页条数
 */
public record MerchantQuery(
        String keyword,
        String categoryCode,
        String areaCode,
        Double lng,
        Double lat,
        Integer radiusMeters,
        String sort,
        int page,
        int size
) {
}

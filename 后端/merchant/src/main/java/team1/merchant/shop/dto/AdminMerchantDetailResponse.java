package team1.merchant.shop.dto;

import team1.merchant.shop.entity.MerchantChangeLog;
import team1.merchant.shop.entity.MerchantLocationLog;
import team1.merchant.shop.entity.MerchantQualification;

import java.util.List;

/**
 * 管理端商家档案详情（管理端专用，不扩展商家端共用的 ShopProfileResponse）。
 *
 * <p>包含基础档案、资质（含有效期）、审核历史（逐版本资料与逐项结果）、
 * 信息变更记录与定位变更记录；投诉与巡检记录通过各自的管理端列表接口按商家查询。</p>
 */
public record AdminMerchantDetailResponse(
        ShopProfileResponse profile,
        List<MerchantQualification> qualifications,
        List<ApplicationDetailView> applications,
        List<MerchantChangeLog> changeLogs,
        List<MerchantLocationLog> locationLogs
) {
}

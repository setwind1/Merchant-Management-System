package team1.merchant.shop.service;

import team1.merchant.shop.dto.ShopProfileResponse;
import team1.merchant.shop.dto.UpdateShopProfileRequest;
import team1.merchant.shop.entity.MerchantProfile;

/**
 * 商家档案与营业状态服务（4.3、4.11、表 13 状态机）。
 *
 * <p>状态变更统一走本服务：校验转移表 → 条件更新（带 status 条件）→ 影响行数判断，
 * 与订单状态机（6.2）同一套写法。</p>
 */
public interface ShopProfileService {

    /**
     * 按账号取商家档案，没有返回 {@code null}。
     */
    MerchantProfile getByAccountId(Long accountId);

    /**
     * 按账号取商家档案，没有抛 30001。
     */
    MerchantProfile requireByAccountId(Long accountId);

    /**
     * 按商家 ID 取档案，没有抛 30001。
     */
    MerchantProfile requireByMerchantId(Long merchantId);

    /**
     * 商家端“我的店铺”视图。
     */
    ShopProfileResponse getProfile(Long merchantId);

    /**
     * 修改资料：仅正常经营状态可改，字段级写变更记录（4.11）。
     */
    ShopProfileResponse updateProfile(Long merchantId, Long operatorAccountId,
                                      UpdateShopProfileRequest request);

    /**
     * 开始营业：休息中 → 营业中，必须已确认位置，记录开始营业时间（4.3.1）。
     */
    ShopProfileResponse startBusiness(Long merchantId);

    /**
     * 结束营业：营业中 → 休息中。
     */
    ShopProfileResponse stopBusiness(Long merchantId);

    /**
     * 暂停接单：营业中 → 暂停接单。
     */
    ShopProfileResponse pauseBusiness(Long merchantId);

    /**
     * 恢复接单：暂停接单 → 营业中。
     */
    ShopProfileResponse resumeBusiness(Long merchantId);

    /**
     * 管理端停用：营业中/休息中/暂停接单 → 被停用，必须填写原因。
     */
    ShopProfileResponse disableByAdmin(Long merchantId, String reason);

    /**
     * 管理端恢复：被停用 → 休息中，恢复后需重新开始营业。
     */
    ShopProfileResponse restoreByAdmin(Long merchantId);

    /**
     * 审核通过：待审核 → 休息中，记录审核通过时间（仅供入驻审核服务调用）。
     */
    void markAuditPassed(Long merchantId);

    /**
     * 审核驳回：待审核 → 已驳回，驳回意见对商家可见。
     */
    void markAuditRejected(Long merchantId, String reason);

    /**
     * 全部商家 ID（公告/任务按“全部商家”下发时展开接收明细用）。
     */
    java.util.List<Long> listAllMerchantIds();

    /**
     * 某品类的商家 ID（按品类下发）。
     */
    java.util.List<Long> listMerchantIdsByCategory(String categoryCode);

    /**
     * 管理端商家列表（5.3）：可按名称搜索、按状态筛选。
     */
    team1.merchant.common.api.PageResult<ShopProfileResponse> adminList(String keyword, String status,
                                                                       int page, int size);

    /**
     * 批量取商家名称（摊位名称），供管理端列表补展示名用；不存在或已删除的商家不在结果中。
     */
    java.util.Map<Long, String> shopNames(java.util.Collection<Long> merchantIds);

    /**
     * 管理端商家档案详情：档案 + 资质 + 信息变更记录 + 定位变更记录。
     * 审核历史由 ShopApplicationService.adminHistory 提供，投诉/巡检通过各自管理端列表查询。
     */
    team1.merchant.shop.dto.AdminMerchantDetailResponse adminDetail(Long merchantId);

    /**
     * 按账号 ID 批量取商家简要信息（用户管理展示商家的归属用）。
     */
    java.util.Map<Long, team1.merchant.shop.dto.MerchantBrief> merchantBriefsByAccountIds(java.util.Collection<Long> accountIds);

    /**
     * 营业状态自动切换（BR-40）：进入营业时段且当日已出摊 → 营业中；
     * 离开营业时段 → 休息中。条件更新，重复执行无副作用，返回变更条数。
     */
    int autoSwitchStatus();
}

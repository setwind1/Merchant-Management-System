package team1.merchant.shop.service;

import team1.merchant.shop.dto.UpdateLocationRequest;

/**
 * 位置服务（4.3.3、BR-24、BR-25）。
 *
 * <p>商家自主更新限频 10 分钟一次并留痕；管理端修正不受限频约束，但必须填写原因。</p>
 */
public interface ShopLocationService {

    /**
     * 商家自主更新位置：限频 10 分钟，记录新老坐标。
     */
    void updateByMerchant(Long merchantId, Long operatorAccountId, UpdateLocationRequest request);

    /**
     * 管理端修正位置：必须填写原因，用于处理虚假定位举报（5.3）。
     */
    void correctByAdmin(Long merchantId, Long adminId, UpdateLocationRequest request, String reason);
}

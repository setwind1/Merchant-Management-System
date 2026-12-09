package team1.merchant.shop.service;

import team1.merchant.common.api.PageResult;
import team1.merchant.shop.dto.MerchantCardResponse;
import team1.merchant.shop.dto.MerchantDetailResponse;
import team1.merchant.shop.dto.MerchantQuery;
import team1.merchant.shop.dto.ScanResultView;

/**
 * 用户端商家浏览服务（3.2）。
 */
public interface ShopBrowseService {

    /**
     * 附近商家列表：只返回用户可见的商家（BR-01、BR-03），
     * 位置超过 2 小时标注、超过 6 小时置底（BR-25）。
     */
    PageResult<MerchantCardResponse> list(MerchantQuery query);

    /**
     * 商家详情；对不可见商家一律返回“商家不存在”，不区分“不存在”与“无权限”。
     */
    MerchantDetailResponse detail(Long merchantId, Double lng, Double lat);

    /**
     * 扫码校验（3.7）：签名与有效期通过后返回商家，并给出是否在 500 米内。
     */
    ScanResultView scan(String scene, String sign, Double lng, Double lat);
}

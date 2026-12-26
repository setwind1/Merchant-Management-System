package team1.merchant.shop.dto;

/**
 * 商家简要信息（管理端跨模块展示用：用户管理列表/详情）。
 */
public record MerchantBrief(Long merchantId, String shopName, String status) {
}

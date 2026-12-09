package team1.merchant.common.port;

/**
 * 账号持有的商家档案（由商家域 shop 模块实现）。
 *
 * @param merchantId 商家档案 ID
 * @param status     商家状态：WAIT_AUDIT / REJECTED / RESTING / OPEN / PAUSED / DISABLED
 */
public record MerchantIdentity(Long merchantId, String status) {
}

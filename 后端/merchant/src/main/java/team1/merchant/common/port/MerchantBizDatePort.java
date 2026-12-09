package team1.merchant.common.port;

import java.time.LocalDate;

/**
 * 营业日端口：把“商家当前营业日”暴露给 catalog、order 等模块（6.7）。
 *
 * <p>营业日的判定依据是商家“最近一次开始营业时间”，数据在 shop 模块的
 * {@code merchant_profile} 里；catalog 与 order 不能直接读那张表（4.2），
 * 因此把判断逻辑留在 shop，通过本端口提供结果。</p>
 */
public interface MerchantBizDatePort {

    /**
     * @param merchantId 商家 ID
     * @return 该商家当前的营业日（不是自然日）
     */
    LocalDate currentBizDate(Long merchantId);
}

package team1.merchant.order.dto;

import java.math.BigDecimal;

/**
 * 某一营业日的订单汇总口径（表 16）。
 *
 * <p>由 order 模块计算并对外提供，stats 模块只做归档与查询，不直接读订单表（4.2）。</p>
 *
 * @param orderCount      已完成订单数（排除取消、拒单与超时未取，BR-22）
 * @param cancelCount     取消单数（用于完成率）
 * @param amount          营业额（应付金额合计）
 * @param shortageCount   发起缺料流程的订单数
 * @param avgMakeSeconds  平均制作时长（接单 → 制作完成）
 * @param avgWaitSeconds  平均等待时长（下单 → 完成）
 */
public record OrderDailySummary(
        int orderCount,
        int cancelCount,
        BigDecimal amount,
        int shortageCount,
        int avgMakeSeconds,
        int avgWaitSeconds
) {
}

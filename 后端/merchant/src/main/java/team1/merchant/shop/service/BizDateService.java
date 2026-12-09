package team1.merchant.shop.service;

import org.springframework.stereotype.Service;
import team1.merchant.shop.entity.MerchantProfile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 营业日服务（6.7）。
 *
 * <p>营业日以“商家当日开始营业的时间”为界，不是自然日。跨零点营业（22:00—次日 02:00）时，
 * 次日凌晨的订单仍计入前一个营业日，取餐号才不会在零点从 A037 跳回 A001。</p>
 *
 * <p>判定规则（按优先级）：</p>
 * <ol>
 *   <li>最近一次开始营业在今天 → 今天；</li>
 *   <li>最近一次开始营业在昨天，且当前时间早于 06:00 → 昨天（视为跨零点时段仍未结束）；</li>
 *   <li>其余情况 → 今天。</li>
 * </ol>
 *
 * <p>06:00 是保守上限：文档未规定具体切点，取“覆盖最晚 02:00 收摊”并留出余量。
 * 若后续出现更晚收摊的商家，应改成按营业时段判断，而不是调大这个常量。</p>
 */
@Service
public class BizDateService {

    /** 跨零点营业的保守截止时间。 */
    private static final LocalTime CROSS_MIDNIGHT_CUTOFF = LocalTime.of(6, 0);

    public LocalDate currentBizDate(MerchantProfile profile) {
        LocalDateTime now = LocalDateTime.now();
        if (profile == null || profile.getOpenBusinessTime() == null) {
            return now.toLocalDate();
        }
        LocalDate openDate = profile.getOpenBusinessTime().toLocalDate();
        if (openDate.equals(now.toLocalDate())) {
            return now.toLocalDate();
        }
        if (openDate.equals(now.toLocalDate().minusDays(1))
                && now.toLocalTime().isBefore(CROSS_MIDNIGHT_CUTOFF)) {
            return now.toLocalDate().minusDays(1);
        }
        return now.toLocalDate();
    }
}

package team1.merchant.shop.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import team1.merchant.shop.service.ShopProfileService;

/**
 * 营业状态自动切换（BR-40、9.3：每分钟）。
 *
 * <p>进入营业时段且“当日已确认出摊”才自动开张；离开营业时段自动休息。
 * 任务本身幂等：条件更新，重复执行不产生副作用。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MerchantStatusAutoSwitchTask {

    private final ShopProfileService shopProfileService;

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void switchStatus() {
        try {
            int changed = shopProfileService.autoSwitchStatus();
            if (changed > 0) {
                log.info("营业状态自动切换 {} 家", changed);
            }
        } catch (Exception e) {
            log.error("营业状态自动切换任务异常", e);
        }
    }
}

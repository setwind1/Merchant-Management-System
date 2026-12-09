package team1.merchant.shop.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import team1.merchant.common.security.Role;
import team1.merchant.infra.cache.RedisKeys;
import team1.merchant.infra.cache.RedisService;
import team1.merchant.notify.enums.NotifyConstants;
import team1.merchant.notify.service.NotifyService;
import team1.merchant.shop.entity.MerchantProfile;
import team1.merchant.shop.entity.MerchantQualification;
import team1.merchant.shop.mapper.MerchantProfileMapper;
import team1.merchant.shop.mapper.MerchantQualificationMapper;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

/**
 * 资质到期提醒（4.11、9.3：每日 09:00，到期前 30 天提醒）。
 *
 * <p>按“商家 + 资质类型 + 提醒日”在 Redis 去重，任务重复执行也只发一次。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QualificationExpireTask {

    private static final int REMIND_DAYS = 30;
    private static final Duration DEDUP_TTL = Duration.ofDays(1);

    private final MerchantQualificationMapper qualificationMapper;
    private final MerchantProfileMapper merchantProfileMapper;
    private final NotifyService notifyService;
    private final RedisService redisService;

    @Scheduled(cron = "0 0 9 * * ?")
    public void remind() {
        try {
            LocalDate target = LocalDate.now().plusDays(REMIND_DAYS);
            List<MerchantQualification> expiring = qualificationMapper.selectList(
                    new LambdaQueryWrapper<MerchantQualification>()
                            .eq(MerchantQualification::getExpireDate, target));
            int reminded = 0;
            for (MerchantQualification qualification : expiring) {
                String dedupKey = RedisKeys.qualificationExpire(
                        qualification.getMerchantId(), qualification.getQualType(), LocalDate.now());
                if (!redisService.setIfAbsent(dedupKey, "1", DEDUP_TTL)) {
                    continue;
                }
                MerchantProfile profile = merchantProfileMapper.selectById(qualification.getMerchantId());
                if (profile == null) {
                    continue;
                }
                notifyService.writeInApp(profile.getAccountId(), Role.MERCHANT,
                        NotifyConstants.MSG_QUALIFICATION, "资质即将到期",
                        "您的" + label(qualification.getQualType()) + "将于 " + target
                                + " 到期，请及时更新",
                        NotifyConstants.BIZ_MERCHANT, qualification.getMerchantId());
                reminded++;
            }
            if (reminded > 0) {
                log.info("资质到期提醒 {} 条", reminded);
            }
        } catch (Exception e) {
            log.error("资质到期提醒任务异常", e);
        }
    }

    private String label(String qualType) {
        return switch (qualType == null ? "" : qualType) {
            case "ID_CARD_FRONT", "ID_CARD_BACK" -> "身份证";
            case "HEALTH_CERT" -> "健康证";
            case "FOOD_LICENSE" -> "食品经营许可证";
            case "SMALL_STALL_FILING" -> "小摊贩备案卡";
            default -> "资质材料";
        };
    }
}

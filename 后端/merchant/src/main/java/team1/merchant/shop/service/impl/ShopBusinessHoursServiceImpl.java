package team1.merchant.shop.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.shop.dto.BusinessHoursRequest;
import team1.merchant.shop.entity.MerchantBusinessHours;
import team1.merchant.shop.mapper.MerchantBusinessHoursMapper;
import team1.merchant.shop.service.ShopBusinessHoursService;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

/**
 * 营业时间服务实现。
 *
 * <p>跨零点时段的判定：{@code start > end} 时，当天 {@code >= start} 与前一天 {@code <= end}
 * 都算在时段内。这是夜宵摊 22:00—次日 02:00 能正确显示“营业中”的关键（BR-40）。</p>
 */
@Service
@RequiredArgsConstructor
public class ShopBusinessHoursServiceImpl implements ShopBusinessHoursService {

    private final MerchantBusinessHoursMapper merchantBusinessHoursMapper;

    @Override
    public List<BusinessHoursRequest.BusinessHourItem> list(Long merchantId) {
        return selectEnabled(merchantId).stream()
                .map(hour -> new BusinessHoursRequest.BusinessHourItem(
                        hour.getWeekday(), hour.getStartTime(), hour.getEndTime(),
                        Integer.valueOf(1).equals(hour.getEnabled())))
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(Long merchantId, List<BusinessHoursRequest.BusinessHourItem> hours) {
        if (hours == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "营业时段不能为空");
        }
        // 整组覆盖：先逻辑删除旧配置，再插入新配置
        merchantBusinessHoursMapper.delete(new LambdaQueryWrapper<MerchantBusinessHours>()
                .eq(MerchantBusinessHours::getMerchantId, merchantId));

        for (BusinessHoursRequest.BusinessHourItem item : hours) {
            validate(item);
            MerchantBusinessHours entity = new MerchantBusinessHours();
            entity.setMerchantId(merchantId);
            entity.setWeekday(item.weekday());
            entity.setStartTime(item.startTime());
            entity.setEndTime(item.endTime());
            entity.setEnabled(item.enabled() == null || item.enabled() ? 1 : 0);
            merchantBusinessHoursMapper.insert(entity);
        }
    }

    @Override
    public boolean isWithinBusinessHours(Long merchantId, LocalDateTime time) {
        if (time == null) {
            return false;
        }
        int weekday = time.getDayOfWeek().getValue();
        int previousWeekday = weekday == 1 ? 7 : weekday - 1;
        LocalTime current = time.toLocalTime();

        for (MerchantBusinessHours hour : selectEnabled(merchantId)) {
            LocalTime start = hour.getStartTime();
            LocalTime end = hour.getEndTime();
            if (start == null || end == null) {
                continue;
            }
            boolean crossMidnight = start.isAfter(end);
            if (!crossMidnight) {
                if (Integer.valueOf(hour.getWeekday()).equals(weekday)
                        && !current.isBefore(start) && !current.isAfter(end)) {
                    return true;
                }
            } else {
                // 当天的后半段：22:00 — 24:00
                if (Integer.valueOf(hour.getWeekday()).equals(weekday) && !current.isBefore(start)) {
                    return true;
                }
                // 次日的凌晨段：00:00 — 02:00
                if (Integer.valueOf(hour.getWeekday()).equals(previousWeekday) && !current.isAfter(end)) {
                    return true;
                }
            }
        }
        return false;
    }

    private List<MerchantBusinessHours> selectEnabled(Long merchantId) {
        return merchantBusinessHoursMapper.selectList(new LambdaQueryWrapper<MerchantBusinessHours>()
                        .eq(MerchantBusinessHours::getMerchantId, merchantId)
                        .eq(MerchantBusinessHours::getEnabled, 1))
                .stream()
                .sorted(Comparator.comparing(MerchantBusinessHours::getWeekday)
                        .thenComparing(MerchantBusinessHours::getStartTime))
                .toList();
    }

    private void validate(BusinessHoursRequest.BusinessHourItem item) {
        if (item == null || item.weekday() == null || item.startTime() == null || item.endTime() == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "营业时段的星期与起止时间不能为空");
        }
        if (item.weekday() < 1 || item.weekday() > 7) {
            throw new BizException(ErrorCode.PARAM_INVALID, "星期取值 1-7");
        }
    }
}

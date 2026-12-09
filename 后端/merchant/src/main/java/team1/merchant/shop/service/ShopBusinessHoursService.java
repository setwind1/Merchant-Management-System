package team1.merchant.shop.service;

import team1.merchant.shop.dto.BusinessHoursRequest;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 营业时间服务（4.3.2、BR-40）。
 *
 * <p>只做配置的读写与“当前是否在营业时段内”的判断；自动开关营业状态由第 4 步的
 * 定时任务调用 {@link #isWithinBusinessHours} 后条件更新（服务端不在这里起线程）。</p>
 */
public interface ShopBusinessHoursService {

    /**
     * 取某商家的全部营业时段，按星期与开始时间排序。
     */
    List<BusinessHoursRequest.BusinessHourItem> list(Long merchantId);

    /**
     * 整组覆盖保存：先逻辑删除原有配置，再写入新配置。
     */
    void save(Long merchantId, List<BusinessHoursRequest.BusinessHourItem> hours);

    /**
     * 判断某一时刻是否落在该商家的某个启用时段内（支持跨零点时段）。
     */
    boolean isWithinBusinessHours(Long merchantId, LocalDateTime time);
}

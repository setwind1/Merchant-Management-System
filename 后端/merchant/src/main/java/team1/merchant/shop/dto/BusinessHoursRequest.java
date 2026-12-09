package team1.merchant.shop.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;
import java.util.List;

/**
 * 营业时段保存请求（4.3.2：按周设置、一天可多时段）。
 *
 * <p>整组覆盖保存：先清空该商家的原有配置再写入，避免前端做差量对账。
 * {@code startTime > endTime} 表示跨零点时段。</p>
 */
public record BusinessHoursRequest(

        @NotNull(message = "营业时段不能为空")
        @Size(max = 50, message = "营业时段过多")
        List<@Valid BusinessHourItem> hours
) {

    /**
     * 单个时段。
     *
     * @param weekday   1-周一 … 7-周日
     * @param startTime 开始时间
     * @param endTime   结束时间，小于开始时间表示跨零点
     * @param enabled   是否启用，null 视为启用
     */
    public record BusinessHourItem(

            @NotNull(message = "星期不能为空")
            @Min(value = 1, message = "星期取值 1-7")
            @Max(value = 7, message = "星期取值 1-7")
            Integer weekday,

            @NotNull(message = "开始时间不能为空")
            LocalTime startTime,

            @NotNull(message = "结束时间不能为空")
            LocalTime endTime,

            Boolean enabled
    ) {
    }
}

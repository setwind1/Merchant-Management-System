package team1.merchant.inspection.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

/**
 * 生成巡检计划（5.5.1：支持按周批量生成，唯一键保证重复点击不重复建）。
 *
 * @param planDate    首次巡检日期
 * @param merchantIds 商家列表
 * @param templateId  巡检项模板
 * @param inspectorId 负责人 admin.id
 * @param weeks       连续周数（1–8），默认 1
 */
public record PlanGenerateRequest(

        @NotNull(message = "巡检日期不能为空")
        LocalDate planDate,

        @NotNull(message = "商家不能为空")
        List<Long> merchantIds,

        Long templateId,

        Long inspectorId,

        Integer weeks
) {
}

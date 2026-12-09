package team1.merchant.inspection.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.inspection.entity.InspectionPlan;

/**
 * 巡检计划 Mapper。
 */
@Mapper
public interface InspectionPlanMapper extends BaseMapper<InspectionPlan> {
}

package team1.merchant.inspection.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.inspection.entity.InspectionRecord;

/**
 * 巡检记录 Mapper。
 */
@Mapper
public interface InspectionRecordMapper extends BaseMapper<InspectionRecord> {
}

package team1.merchant.inspection.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.inspection.entity.InspectionRecordItem;

/**
 * 巡检记录明细 Mapper。
 */
@Mapper
public interface InspectionRecordItemMapper extends BaseMapper<InspectionRecordItem> {
}

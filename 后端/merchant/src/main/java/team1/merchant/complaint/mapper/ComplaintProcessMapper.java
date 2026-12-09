package team1.merchant.complaint.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.complaint.entity.ComplaintProcess;

/**
 * 投诉处理流水 Mapper（只追加）。
 */
@Mapper
public interface ComplaintProcessMapper extends BaseMapper<ComplaintProcess> {
}

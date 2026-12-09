package team1.merchant.complaint.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.complaint.entity.Complaint;

/**
 * 投诉 Mapper。
 */
@Mapper
public interface ComplaintMapper extends BaseMapper<Complaint> {
}

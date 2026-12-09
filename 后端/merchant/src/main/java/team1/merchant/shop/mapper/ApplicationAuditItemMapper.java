package team1.merchant.shop.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.shop.entity.ApplicationAuditItem;

/**
 * 逐项审核结论 Mapper。
 */
@Mapper
public interface ApplicationAuditItemMapper extends BaseMapper<ApplicationAuditItem> {
}

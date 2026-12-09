package team1.merchant.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.order.entity.OrderChangeRecord;

/**
 * 订单变更记录 Mapper（只追加）。
 */
@Mapper
public interface OrderChangeRecordMapper extends BaseMapper<OrderChangeRecord> {
}

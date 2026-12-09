package team1.merchant.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.order.entity.OrderItemOption;

/**
 * 订单明细选项 Mapper。
 */
@Mapper
public interface OrderItemOptionMapper extends BaseMapper<OrderItemOption> {
}

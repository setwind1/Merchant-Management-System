package team1.merchant.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.order.entity.Orders;

/**
 * 订单主表 Mapper。{@code orders} 只由 order 模块写。
 */
@Mapper
public interface OrdersMapper extends BaseMapper<Orders> {
}

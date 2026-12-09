package team1.merchant.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.order.entity.OrderShortage;

/**
 * 缺料申请 Mapper。
 */
@Mapper
public interface OrderShortageMapper extends BaseMapper<OrderShortage> {
}

package team1.merchant.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.order.entity.OrderShortageItem;

/**
 * 缺料明细 Mapper。
 */
@Mapper
public interface OrderShortageItemMapper extends BaseMapper<OrderShortageItem> {
}

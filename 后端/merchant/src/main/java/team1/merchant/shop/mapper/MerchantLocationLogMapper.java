package team1.merchant.shop.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.shop.entity.MerchantLocationLog;

/**
 * 定位变更记录 Mapper（只追加）。
 */
@Mapper
public interface MerchantLocationLogMapper extends BaseMapper<MerchantLocationLog> {
}

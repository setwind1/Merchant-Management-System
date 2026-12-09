package team1.merchant.shop.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.shop.entity.MerchantChangeLog;

/**
 * 商家信息变更记录 Mapper（只追加）。
 */
@Mapper
public interface MerchantChangeLogMapper extends BaseMapper<MerchantChangeLog> {
}

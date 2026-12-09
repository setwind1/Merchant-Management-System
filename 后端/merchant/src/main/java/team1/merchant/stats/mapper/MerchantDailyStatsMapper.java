package team1.merchant.stats.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.stats.entity.MerchantDailyStats;

/**
 * 营业日汇总 Mapper。
 */
@Mapper
public interface MerchantDailyStatsMapper extends BaseMapper<MerchantDailyStats> {
}

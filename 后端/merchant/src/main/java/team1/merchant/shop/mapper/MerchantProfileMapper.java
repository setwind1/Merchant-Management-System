package team1.merchant.shop.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.shop.entity.MerchantProfile;

/**
 * 商家档案 Mapper。{@code merchant_profile} 只由 shop 模块写（D-01）。
 */
@Mapper
public interface MerchantProfileMapper extends BaseMapper<MerchantProfile> {
}

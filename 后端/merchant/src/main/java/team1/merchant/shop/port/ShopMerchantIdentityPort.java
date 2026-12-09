package team1.merchant.shop.port;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team1.merchant.common.port.MerchantIdentity;
import team1.merchant.common.port.MerchantIdentityPort;
import team1.merchant.shop.entity.MerchantProfile;
import team1.merchant.shop.mapper.MerchantProfileMapper;

/**
 * 商家档案端口实现：把 shop 的 {@code merchant_profile} 暴露给 auth 模块。
 *
 * <p>第 2 步 auth 只依赖 common 里的 {@link MerchantIdentityPort}，本实现出现后，
 * common 的兜底空实现自动失效，登录即可拿到商家身份与状态。</p>
 */
@Component
@RequiredArgsConstructor
public class ShopMerchantIdentityPort implements MerchantIdentityPort {

    private final MerchantProfileMapper merchantProfileMapper;

    @Override
    public MerchantIdentity findByAccountId(Long accountId) {
        if (accountId == null) {
            return null;
        }
        MerchantProfile profile = merchantProfileMapper.selectOne(new LambdaQueryWrapper<MerchantProfile>()
                .eq(MerchantProfile::getAccountId, accountId)
                .last("limit 1"));
        return profile == null ? null : new MerchantIdentity(profile.getId(), profile.getStatus());
    }
}

package team1.merchant.shop.port;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team1.merchant.common.port.MerchantBizDatePort;
import team1.merchant.shop.entity.MerchantProfile;
import team1.merchant.shop.mapper.MerchantProfileMapper;
import team1.merchant.shop.service.BizDateService;

import java.time.LocalDate;

/**
 * 营业日端口的 shop 实现：catalog 与 order 通过它拿到“商家当前营业日”。
 */
@Component
@RequiredArgsConstructor
public class ShopMerchantBizDatePort implements MerchantBizDatePort {

    private final MerchantProfileMapper merchantProfileMapper;
    private final BizDateService bizDateService;

    @Override
    public LocalDate currentBizDate(Long merchantId) {
        MerchantProfile profile = merchantProfileMapper.selectById(merchantId);
        return bizDateService.currentBizDate(profile);
    }
}

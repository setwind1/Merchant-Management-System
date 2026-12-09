package team1.merchant.common.port;

/**
 * 商家档案查询端口（hexagonal port）。
 *
 * <p>为什么做成端口而不是让 auth 直接查 {@code merchant_profile}：表归 shop 模块所有，
 * 跨模块只能调对方 Service（4.2）。auth 需要“这个账号有没有商家档案、商家 ID 是多少”
 * 才能签发双身份令牌，但 auth 不能在 shop 之前完成编译，所以把依赖反转成
 * common 里的接口，由 shop 模块在第 3 步提供实现（{@code ShopMerchantIdentityPort}）。</p>
 */
public interface MerchantIdentityPort {

    /**
     * @param accountId 账号 ID
     * @return 该账号的商家档案；没有则返回 {@code null}
     */
    MerchantIdentity findByAccountId(Long accountId);
}

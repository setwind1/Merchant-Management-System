package team1.merchant.account.service;

import team1.merchant.account.dto.AdminUserView;
import team1.merchant.account.entity.Account;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.security.Role;

/**
 * 账号服务：登录相关的账号读写、手机号绑定、状态校验。
 *
 * <p>本模块独占 {@code account} 与 {@code user_profile} 两张表（4.3），其他模块
 * 需要账号信息时通过本接口，不直接注入 AccountMapper。</p>
 */
public interface AccountService {

    /**
     * 按 openid 查账号，不存在返回 {@code null}。
     */
    Account findByOpenid(String openid);

    /**
     * 按 ID 查账号，不存在抛 20001。
     */
    Account getById(Long accountId);

    /**
     * 取账号并校验状态：封禁抛 20002（带原因），注销抛 20001。
     */
    Account requireActive(Long accountId);

    /**
     * 首次登录自动建号，同时创建用户档案（2.1、3.1.1）。
     */
    Account createByOpenid(String openid, String unionid);

    /**
     * 更新最近登录时间与上次使用的身份。
     */
    void touchLogin(Long accountId, Role role);

    /**
     * 绑定手机号：校验格式与唯一性，密文 + 哈希双列写入。
     */
    void bindPhone(Long accountId, String phone);

    /**
     * 是否已绑定手机号（未绑定不能下单，BR-04）。
     */
    boolean isPhoneBound(Account account);

    /**
     * 解密并脱敏后的手机号，未绑定时返回 {@code null}。
     */
    String maskedPhone(Account account);

    /**
     * 手机号是否已被其他账号绑定。
     */
    boolean isPhoneOccupied(String phone, Long excludeAccountId);

    // ===================== 管理端（5.7） =====================

    /**
     * 用户列表：可按状态筛选、按昵称或完整手机号搜索。
     */
    PageResult<AdminUserView> adminList(String keyword, String status, int page, int size);

    /**
     * 按同样的筛选条件取导出用列表（最多 10000 条）。
     */
    java.util.List<AdminUserView> adminExportList(String keyword, String status);

    /**
     * 封禁账号：同时写入账号级阻断标记，使已签发令牌立即失效（5.7.2）。
     */
    void ban(Long accountId, String reason);

    void unban(Long accountId);

    /**
     * 管理员核验后修改手机号（3.1.2）。
     */
    void changePhone(Long accountId, String phone);

    /**
     * 注销（软删除）：不可登录，历史订单与投诉保留（5.7.3）。
     */
    void close(Long accountId, String reason);

    /**
     * 查看完整手机号（敏感操作，调用方必须写审计）。
     */
    String decryptPhone(Long accountId);

    /**
     * 批量按账号 ID 取账号（不分页，仅供管理端用户导出使用）。
     */
    java.util.List<Account> listByIds(java.util.Collection<Long> accountIds);
}

package team1.merchant.infra.wx;

/**
 * 微信小程序登录客户端。
 *
 * <p>只做一件事：code → openid/unionid/session_key。回调地址与实现可替换
 * （真实微信 / Mock），auth 模块只依赖本接口。</p>
 */
public interface WxMiniAppClient {

    /**
     * @param code 小程序 {@code uni.login} 拿到的临时 code
     * @return 会话信息；调用失败抛 {@code BizException(20006)}
     */
    WxSession code2Session(String code);
}

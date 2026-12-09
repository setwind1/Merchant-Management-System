package team1.merchant.infra.wx;

import java.util.Map;

/**
 * 订阅消息发送通道（增强通道，允许失败，6.1、7.8）。
 *
 * <p>真实实现需要 access_token 管理与模板 ID 配置；本期先用 Mock，
 * 接入 WxJava 时只替换实现，不动 notify 模块。</p>
 */
public interface SubscribeMessageClient {

    /**
     * @param accountId    接收账号
     * @param templateType 模板类型
     * @param pagePath     点击跳转路径
     * @param params       模板参数
     * @return 是否发送成功
     */
    boolean send(Long accountId, String templateType, String pagePath, Map<String, Object> params);
}

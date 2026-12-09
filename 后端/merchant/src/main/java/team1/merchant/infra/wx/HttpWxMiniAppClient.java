package team1.merchant.infra.wx;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;

/**
 * 真实微信 code2session 实现（{@code wx.mock-enabled=false} 时生效）。
 *
 * <p>只发一次 HTTP GET，不引入微信 SDK：本项目用到的微信能力（登录、订阅消息、
 * 小程序码）各是独立接口，订阅消息在 notify 模块另做封装，登录这里用 RestClient
 * 足够，也便于在断网环境用 Mock 替换。AppSecret 只在服务端使用，不返回前端。</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "wx", name = "mock-enabled", havingValue = "false")
public class HttpWxMiniAppClient implements WxMiniAppClient {

    private static final String GRANT_TYPE = "authorization_code";

    private final WxProperties properties;
    private final RestClient restClient;

    public HttpWxMiniAppClient(WxProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) properties.getConnectTimeout().toMillis());
        factory.setReadTimeout((int) properties.getReadTimeout().toMillis());
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public WxSession code2Session(String code) {
        if (!StringUtils.hasText(properties.getAppid()) || !StringUtils.hasText(properties.getSecret())) {
            throw new BizException(ErrorCode.WX_LOGIN_FAILED, "微信 AppID/AppSecret 未配置");
        }
        try {
            WxCode2SessionResponse response = restClient.get()
                    .uri(properties.getJscode2sessionUrl(), builder -> builder
                            .queryParam("appid", properties.getAppid())
                            .queryParam("secret", properties.getSecret())
                            .queryParam("js_code", code)
                            .queryParam("grant_type", GRANT_TYPE)
                            .build())
                    .retrieve()
                    .body(WxCode2SessionResponse.class);

            if (response == null || !StringUtils.hasText(response.getOpenid())) {
                log.warn("微信登录失败 errcode={} errmsg={}",
                        response == null ? null : response.getErrcode(),
                        response == null ? null : response.getErrmsg());
                throw new BizException(ErrorCode.WX_LOGIN_FAILED);
            }
            if (response.getErrcode() != null && response.getErrcode() != 0) {
                log.warn("微信登录失败 errcode={} errmsg={}", response.getErrcode(), response.getErrmsg());
                throw new BizException(ErrorCode.WX_LOGIN_FAILED);
            }
            return new WxSession(response.getOpenid(), response.getUnionid(), response.getSessionKey());
        } catch (RestClientException e) {
            log.error("调用微信 code2session 异常", e);
            throw new BizException(ErrorCode.WX_LOGIN_FAILED);
        }
    }
}

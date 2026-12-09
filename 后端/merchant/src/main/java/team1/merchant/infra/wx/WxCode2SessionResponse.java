package team1.merchant.infra.wx;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * code2session 的响应体（字段名与微信返回一致）。
 */
@Data
public class WxCode2SessionResponse {

    @JsonProperty("openid")
    private String openid;

    @JsonProperty("session_key")
    private String sessionKey;

    @JsonProperty("unionid")
    private String unionid;

    @JsonProperty("errcode")
    private Integer errcode;

    @JsonProperty("errmsg")
    private String errmsg;
}

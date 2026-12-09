package team1.merchant.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import team1.merchant.infra.sms.SmsScene;

/**
 * 发送短信验证码请求。
 *
 * <p>本期只开放绑定手机号场景；商家验证码登录（4.2 备用方式）在第 3 步随
 * shop 模块一起开放。</p>
 *
 * @param phone 手机号
 * @param scene 使用场景
 */
public record SmsCodeRequest(

        @NotBlank(message = "手机号不能为空")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
        String phone,

        @NotNull(message = "短信场景不能为空")
        SmsScene scene
) {
}

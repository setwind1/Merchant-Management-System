package team1.merchant.auth.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 微信登录请求：小程序 {@code uni.login} 拿到的临时 code（3.1.1）。
 *
 * @param code 临时登录凭证，只能使用一次
 */
public record LoginRequest(

        @NotBlank(message = "登录凭证不能为空")
        String code
) {
}

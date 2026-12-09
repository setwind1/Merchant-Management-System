package team1.merchant.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 管理端登录请求（5.1：账号密码 + 图形验证码）。
 */
public record AdminLoginRequest(

        @NotBlank(message = "账号不能为空")
        @Size(max = 50, message = "账号过长")
        String username,

        @NotBlank(message = "密码不能为空")
        @Size(max = 64, message = "密码过长")
        String password,

        @NotBlank(message = "验证码标识不能为空")
        String captchaId,

        @NotBlank(message = "验证码不能为空")
        String captchaCode
) {
}

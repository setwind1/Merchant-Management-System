package team1.merchant.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 管理员修改自身密码（校验原密码；新密码强度由服务端统一校验）。
 */
public record ChangePasswordRequest(

        @NotBlank(message = "原密码不能为空")
        @Size(max = 64, message = "原密码过长")
        String oldPassword,

        @NotBlank(message = "新密码不能为空")
        @Size(max = 64, message = "新密码过长")
        String newPassword
) {
}

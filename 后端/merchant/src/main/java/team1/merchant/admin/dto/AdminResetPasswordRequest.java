package team1.merchant.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 超级管理员重置他人密码（敏感操作，必须填写理由）。
 */
public record AdminResetPasswordRequest(

        @NotBlank(message = "新密码不能为空")
        @Size(max = 64, message = "新密码过长")
        String newPassword,

        @NotBlank(message = "理由不能为空")
        @Size(max = 255, message = "理由过长")
        String reason
) {
}

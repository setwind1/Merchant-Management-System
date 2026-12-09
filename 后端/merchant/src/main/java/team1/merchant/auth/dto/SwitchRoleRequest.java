package team1.merchant.auth.dto;

import jakarta.validation.constraints.NotNull;
import team1.merchant.common.security.Role;

/**
 * 切换身份请求（5.3）：只允许切到 USER / MERCHANT。
 *
 * <p>服务端校验目标档案确实存在，然后重新签发令牌；切换不改变账号，
 * 也不影响进行中的订单（3.1.1）。</p>
 */
public record SwitchRoleRequest(

        @NotNull(message = "目标身份不能为空")
        Role role
) {
}

package team1.merchant.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 新增管理员。
 *
 * @param modules 不传或 null 默认全部模块；显式传空数组表示无模块权限
 */
public record AdminCreateRequest(

        @NotBlank(message = "账号不能为空")
        @Size(max = 50, message = "账号最长 50 位")
        String username,

        @NotBlank(message = "密码不能为空")
        @Size(max = 64, message = "密码过长")
        String password,

        @Size(max = 32, message = "姓名最长 32 字")
        String realName,

        List<String> modules
) {
}

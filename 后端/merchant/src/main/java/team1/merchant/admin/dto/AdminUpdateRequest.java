package team1.merchant.admin.dto;

import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 修改管理员：只更新请求里出现的字段；isSuper / username / status 不允许通过接口修改。
 *
 * @param modules 不传或 null 不修改；显式传空数组表示清空模块权限
 */
public record AdminUpdateRequest(

        @Size(max = 32, message = "姓名最长 32 字")
        String realName,

        List<String> modules
) {
}

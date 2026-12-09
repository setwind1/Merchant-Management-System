package team1.merchant.account.dto;

import jakarta.validation.constraints.Size;

/**
 * 个人资料修改请求（表 9）。
 *
 * <p>字段为 {@code null} 表示不修改；手机号不可自助修改，所以这里没有手机号。</p>
 *
 * @param nickname     昵称，非必填，最长 64 字
 * @param avatar       头像 URL，非必填
 * @param gender       性别：UNKNOWN / MALE / FEMALE
 * @param commonRemark 常用备注（忌口、少辣），不自动带入订单
 */
public record UpdateProfileRequest(

        @Size(max = 64, message = "昵称最长 64 字")
        String nickname,

        @Size(max = 500, message = "头像地址过长")
        String avatar,

        String gender,

        @Size(max = 255, message = "常用备注最长 255 字")
        String commonRemark
) {
}

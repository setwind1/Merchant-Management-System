package team1.merchant.shop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;

/**
 * 商家资料修改请求（4.11：即时生效、不审核，字段级留痕）。
 *
 * <p>手机号是账号层的，不在本请求里；这里改的是对外联系电话。</p>
 */
public record UpdateShopProfileRequest(

        @Size(max = 64, message = "摊车名称最长 64 字")
        String shopName,

        @Size(max = 500, message = "头像地址过长")
        String avatar,

        @Size(max = 32)
        String categoryCode,

        @Size(max = 32)
        String areaCode,

        @Size(max = 500, message = "商家简介最长 500 字")
        String intro,

        @Pattern(regexp = "^1[3-9]\\d{9}$|^0\\d{2,3}-?\\d{7,8}$", message = "联系电话格式不正确")
        String contactPhone,

        @Min(value = 1, message = "同时制作数至少为 1")
        @Max(value = 20, message = "同时制作数过大")
        Integer parallelCount,

        @Min(value = 0, message = "缓冲时间不能为负")
        @Max(value = 120, message = "缓冲时间过大")
        Integer bufferMinutes,

        Integer voiceEnabled,

        LocalTime quietStart,

        LocalTime quietEnd
) {
}

package team1.merchant.shop.dto;

import java.time.LocalDateTime;

/**
 * 摊位小程序码视图（4.7）。
 *
 * <p>{@code imageUrl} 需要调微信 getUnlimited 接口生成，本期为 Mock（返回 null），
 * 扫码校验所需的 scene 与 sign 已可用。</p>
 */
public record QrcodeView(
        Long id,
        String scene,
        String sign,
        String expireType,
        LocalDateTime expireTime,
        String imageUrl,
        String status
) {
}

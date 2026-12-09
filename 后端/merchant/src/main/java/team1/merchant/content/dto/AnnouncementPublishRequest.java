package team1.merchant.content.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 发布公告（5.4.1）。
 *
 * @param scopeType  ALL / MERCHANT / CATEGORY
 * @param scopeValue MERCHANT 时为商家 ID 列表，CATEGORY 时为品类编码列表
 * @param publishType NOW / SCHEDULED
 */
public record AnnouncementPublishRequest(

        @NotBlank(message = "标题不能为空")
        @Size(max = 100, message = "标题最长 100 字")
        String title,

        @NotBlank(message = "正文不能为空")
        String content,

        @NotBlank(message = "接收范围不能为空")
        String scopeType,

        List<String> scopeValue,

        Boolean needReceipt,

        String publishType,

        LocalDateTime publishTime,

        LocalDateTime expireTime
) {
}

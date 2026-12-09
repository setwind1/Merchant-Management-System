package team1.merchant.content.dto;

import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 任务提交（4.8.2：文字、图片或文件，可多次提交）。
 */
public record TaskSubmitRequest(

        @Size(max = 5000, message = "文字材料过长")
        String content,

        List<Long> fileIds
) {
}

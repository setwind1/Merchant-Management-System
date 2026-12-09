package team1.merchant.content.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 公告接收明细，对应 {@code announcement_receiver}（表 27）。
 *
 * <p>发布时一次性展开为具体商家，而不是查询时动态匹配。</p>
 */
@Data
@TableName("announcement_receiver")
public class AnnouncementReceiver {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long announcementId;

    private Long merchantId;

    private LocalDateTime readTime;

    private LocalDateTime createTime;
}

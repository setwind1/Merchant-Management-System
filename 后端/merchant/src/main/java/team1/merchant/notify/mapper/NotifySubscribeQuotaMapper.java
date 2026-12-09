package team1.merchant.notify.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.notify.entity.NotifySubscribeQuota;

/**
 * 订阅消息授权次数 Mapper。
 */
@Mapper
public interface NotifySubscribeQuotaMapper extends BaseMapper<NotifySubscribeQuota> {
}

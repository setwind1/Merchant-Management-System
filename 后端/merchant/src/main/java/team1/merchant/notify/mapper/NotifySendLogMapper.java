package team1.merchant.notify.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.notify.entity.NotifySendLog;

/**
 * 订阅消息发送记录 Mapper。
 */
@Mapper
public interface NotifySendLogMapper extends BaseMapper<NotifySendLog> {
}

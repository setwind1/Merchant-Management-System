package team1.merchant.notify.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.notify.entity.Message;

/**
 * 站内消息 Mapper。
 */
@Mapper
public interface MessageMapper extends BaseMapper<Message> {
}

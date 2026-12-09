package team1.merchant.content.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.content.entity.TaskSubmission;

/**
 * 任务提交记录 Mapper。
 */
@Mapper
public interface TaskSubmissionMapper extends BaseMapper<TaskSubmission> {
}

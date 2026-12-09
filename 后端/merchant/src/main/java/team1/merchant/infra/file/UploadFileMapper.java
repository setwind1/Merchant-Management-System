package team1.merchant.infra.file;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 文件元数据 Mapper。{@code upload_file} 归 infra 模块所有（4.3），
 * 其他模块通过 {@link FileStorageService} 访问，不直接注入本 Mapper。
 */
@Mapper
public interface UploadFileMapper extends BaseMapper<UploadFile> {
}

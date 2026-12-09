package team1.merchant.admin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import team1.merchant.admin.entity.SysDict;
import team1.merchant.admin.mapper.SysDictMapper;
import team1.merchant.admin.service.DictService;

import java.util.List;

/**
 * 字典只读实现。
 */
@Service
@RequiredArgsConstructor
public class DictServiceImpl implements DictService {

    private final SysDictMapper sysDictMapper;

    @Override
    public List<SysDict> list(String dictType) {
        return sysDictMapper.selectList(new LambdaQueryWrapper<SysDict>()
                .eq(StringUtils.hasText(dictType), SysDict::getDictType, dictType)
                .eq(SysDict::getStatus, "ENABLED")
                .orderByAsc(SysDict::getDictType)
                .orderByAsc(SysDict::getSortNo));
    }
}

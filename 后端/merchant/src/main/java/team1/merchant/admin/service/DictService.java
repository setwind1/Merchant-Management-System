package team1.merchant.admin.service;

import team1.merchant.admin.entity.SysDict;

import java.util.List;

/**
 * 字典只读服务（表 45：本期不提供维护界面，由开发维护数据）。
 */
public interface DictService {

    /**
     * 按类型取启用中的字典项。
     */
    List<SysDict> list(String dictType);
}

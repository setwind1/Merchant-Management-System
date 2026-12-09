package team1.merchant.account.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.account.entity.Account;

/**
 * 账号 Mapper。{@code account} 表归 account 模块所有。
 */
@Mapper
public interface AccountMapper extends BaseMapper<Account> {
}

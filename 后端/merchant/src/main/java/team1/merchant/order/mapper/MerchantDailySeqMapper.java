package team1.merchant.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import team1.merchant.order.entity.MerchantDailySeq;

import java.time.LocalDate;

/**
 * 取餐号发号器 Mapper。
 *
 * <p>关键点（6.1 第 5 步）：<b>当天第一单走 INSERT 分支，不会执行
 * {@code ON DUPLICATE KEY UPDATE} 里的 {@code LAST_INSERT_ID(expr)}</b>。
 * 若初始值写成普通常量，首单会取到 0（取餐号 A000）。因此初始值也包在函数里：
 * {@code last_insert_id(1)}，首单得到 1，之后 2、3……</p>
 *
 * <p>两条语句必须在同一事务（同一连接）内执行，{@code last_insert_id()} 才是本连接的值。</p>
 */
@Mapper
public interface MerchantDailySeqMapper extends BaseMapper<MerchantDailySeq> {

    @Insert("""
            insert into merchant_daily_seq (id, merchant_id, biz_date, prefix, current_seq)
            values (#{id}, #{merchantId}, #{bizDate}, #{prefix}, last_insert_id(1))
            on duplicate key update current_seq = last_insert_id(current_seq + 1)
            """)
    int upsertAndIncrement(@Param("id") Long id,
                           @Param("merchantId") Long merchantId,
                           @Param("bizDate") LocalDate bizDate,
                           @Param("prefix") String prefix);

    @Select("select last_insert_id()")
    Long lastInsertId();
}

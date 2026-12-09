package team1.merchant.order.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.order.mapper.MerchantDailySeqMapper;

import java.time.LocalDate;

/**
 * 取餐号发号器（3.4.4、BR-12）。
 *
 * <p>必须与下单在同一个事务里：{@code last_insert_id()} 是连接级状态，
 * 换连接就取不到刚自增的值。</p>
 */
@Service
@RequiredArgsConstructor
public class PickupNoService {

    private static final String PREFIX = "A";
    private static final String NUMBER_FORMAT = "A%03d";
    private static final int MAX_SEQ = 999;

    private final MerchantDailySeqMapper merchantDailySeqMapper;

    /**
     * 分配当天下一个取餐号，例如 A001。
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public String nextPickupNo(Long merchantId, LocalDate bizDate) {
        merchantDailySeqMapper.upsertAndIncrement(IdWorker.getId(), merchantId, bizDate, PREFIX);
        Long seq = merchantDailySeqMapper.lastInsertId();
        if (seq == null || seq <= 0) {
            throw new BizException(ErrorCode.PICKUP_NO_DUPLICATE);
        }
        if (seq > MAX_SEQ) {
            // 一天超过 999 单超出 A001-A999 的位数，继续用 4 位序号，避免重号
            return PREFIX + seq;
        }
        return String.format(NUMBER_FORMAT, seq);
    }
}

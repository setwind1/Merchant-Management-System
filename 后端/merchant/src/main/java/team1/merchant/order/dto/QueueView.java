package team1.merchant.order.dto;

import java.time.LocalDateTime;

/**
 * 队列与预计等待（3.5）。
 *
 * @param onlineCount        对外“前方 N 单”：只统计线上单
 * @param totalWorkMinutes   Σ(单笔制作时长)，含到店单
 * @param waitMinutes        预计等待 = ceil(ΣT / P) + B
 * @param estimatedPickupTime 预计取餐时间
 * @param parallelCount      商家同时制作数 P
 */
public record QueueView(
        int onlineCount,
        int totalWorkMinutes,
        int waitMinutes,
        LocalDateTime estimatedPickupTime,
        Integer parallelCount
) {
}

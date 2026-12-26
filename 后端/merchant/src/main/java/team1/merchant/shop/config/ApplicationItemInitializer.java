package team1.merchant.shop.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import team1.merchant.shop.entity.ApplicationItem;
import team1.merchant.shop.mapper.ApplicationItemMapper;

/**
 * 入驻资料项种子初始化器。
 *
 * <p>建表脚本是纯 DDL，不含初始数据；这里在启动时按固定 {@code item_code} 幂等补齐缺少的资料项，
 * 不覆盖已存在的记录。种子 ID 固定，保证历史审核记录按 {@code item_id} 或 {@code item_code}
 * 都能对应到资料项定义。</p>
 *
 * <p><b>定位</b>：这是“开发/数据库维护的只读配置”，不是管理端可配置功能；资料项维护界面另做。</p>
 *
 * <p>itemCode 与申请快照的固定对应关系：</p>
 * <pre>
 * SUBJECT:       OPERATOR_NAME→SUBJECT.operatorName, ID_CARD→SUBJECT.idCard(脱敏),
 *                CONTACT_PHONE→SUBJECT.contactPhone
 * BUSINESS:      SHOP_NAME→BUSINESS.shopName, CATEGORY_CODE→BUSINESS.categoryCode,
 *                AREA_CODE→BUSINESS.areaCode, INTRO→BUSINESS.intro
 * QUALIFICATION: ID_CARD_FRONT / ID_CARD_BACK / HEALTH_CERT / FOOD_LICENSE / SMALL_STALL_FILING
 *                → QUALIFICATION[qualType=itemCode]
 * LOCATION:      ADDRESS→LOCATION.address, LNG→LOCATION.lng, LAT→LOCATION.lat,
 *                STALL_MARK→LOCATION.stallMark
 * </pre>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ApplicationItemInitializer implements ApplicationRunner {

    private static final String GROUP_SUBJECT = "SUBJECT";
    private static final String GROUP_BUSINESS = "BUSINESS";
    private static final String GROUP_QUALIFICATION = "QUALIFICATION";
    private static final String GROUP_LOCATION = "LOCATION";

    private final ApplicationItemMapper applicationItemMapper;

    @Value("${application.item.init.enabled:true}")
    private boolean enabled;

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        Seed[] seeds = seeds();
        int inserted = 0;
        for (Seed seed : seeds) {
            Long count = applicationItemMapper.selectCount(new LambdaQueryWrapper<ApplicationItem>()
                    .eq(ApplicationItem::getItemCode, seed.itemCode()));
            if (count != null && count > 0) {
                continue;
            }
            ApplicationItem item = new ApplicationItem();
            item.setId(seed.id());
            item.setItemGroup(seed.group());
            item.setItemCode(seed.itemCode());
            item.setItemName(seed.itemName());
            item.setValueType(seed.valueType());
            item.setRequired(seed.required());
            item.setMaxLength(seed.maxLength());
            item.setSortNo(seed.sortNo());
            item.setEnabled(1);
            try {
                applicationItemMapper.insert(item);
                inserted++;
            } catch (org.springframework.dao.DuplicateKeyException e) {
                // 同 item_code 已被逻辑删除的记录仍占用唯一索引：不覆盖、不静默重建，记录告警由人工处理
                log.warn("入驻资料项编码已存在（可能已逻辑删除），跳过种子 itemCode={}", seed.itemCode());
            }
        }
        if (inserted > 0) {
            log.info("已补齐入驻资料项种子 {} 条（共 {} 条定义）", inserted, seeds.length);
        }
    }

    /**
     * 固定种子清单：ID、编码一经确定不再修改。
     */
    public static Seed[] seeds() {
        return new Seed[]{
                new Seed(9000000000000000001L, GROUP_SUBJECT, "OPERATOR_NAME", "经营者姓名", "TEXT", 1, 32, 0),
                new Seed(9000000000000000002L, GROUP_SUBJECT, "ID_CARD", "身份证号", "ID_CARD", 1, 18, 1),
                new Seed(9000000000000000003L, GROUP_SUBJECT, "CONTACT_PHONE", "联系电话", "PHONE", 1, 11, 2),

                new Seed(9000000000000000004L, GROUP_BUSINESS, "SHOP_NAME", "摊位名称", "TEXT", 1, 64, 0),
                new Seed(9000000000000000005L, GROUP_BUSINESS, "CATEGORY_CODE", "主营品类", "TEXT", 0, 32, 1),
                new Seed(9000000000000000006L, GROUP_BUSINESS, "AREA_CODE", "经营区域", "TEXT", 0, 32, 2),
                new Seed(9000000000000000007L, GROUP_BUSINESS, "INTRO", "商家简介", "TEXT", 0, 500, 3),

                new Seed(9000000000000000008L, GROUP_QUALIFICATION, "ID_CARD_FRONT", "身份证正面", "FILE", 0, null, 0),
                new Seed(9000000000000000009L, GROUP_QUALIFICATION, "ID_CARD_BACK", "身份证反面", "FILE", 0, null, 1),
                new Seed(9000000000000000010L, GROUP_QUALIFICATION, "HEALTH_CERT", "健康证", "FILE", 0, null, 2),
                new Seed(9000000000000000011L, GROUP_QUALIFICATION, "FOOD_LICENSE", "食品经营许可证", "FILE", 0, null, 3),
                new Seed(9000000000000000012L, GROUP_QUALIFICATION, "SMALL_STALL_FILING", "小摊贩备案卡", "FILE", 0, null, 4),

                new Seed(9000000000000000013L, GROUP_LOCATION, "ADDRESS", "地址", "TEXT", 0, 255, 0),
                new Seed(9000000000000000014L, GROUP_LOCATION, "LNG", "经度", "TEXT", 0, null, 1),
                new Seed(9000000000000000015L, GROUP_LOCATION, "LAT", "纬度", "TEXT", 0, null, 2),
                new Seed(9000000000000000016L, GROUP_LOCATION, "STALL_MARK", "摊位标识", "TEXT", 0, 100, 3)
        };
    }

    /**
     * 资料项种子定义。
     */
    public record Seed(Long id, String group, String itemCode, String itemName,
                       String valueType, int required, Integer maxLength, int sortNo) {
    }
}

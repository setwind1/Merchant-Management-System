package team1.merchant.common.audit;

import org.springframework.stereotype.Component;
import team1.merchant.common.audit.AuditLogRecord;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 瀹¤蹇収鑴辨晱锛氬湪鍐欏叆瀹¤璁板綍鏃跺嵆瀵规晱鎰熼敭鎺╃爜锛岄伩鍏嶆槑鏂囪惤搴擄紱
 * 鏌ヨ鍘嗗彶蹇収鏃跺啀鎺╃爜涓€娆★紝鍏煎姝ゅ墠宸茬粡鍐欏叆鐨勬槑鏂囧揩鐓с€? *
 * <p>鍙鐞嗗瓧绗︿覆鍊硷紝鍏朵粬绫诲瀷鍘熸牱淇濈暀锛涗笉鏀瑰姩闈炴晱鎰熷瓧娈点€?/p>
 */
@Component
public class AuditSnapshotMasker {

    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "contactPhone", "phone", "idCard", "idCardCipher", "phoneCipher", "phoneHash",
            "passwordHash", "tokenVersion", "openid", "unionid");

    /**
     * 瀵逛竴鏉″璁¤褰曠殑鍓嶅悗蹇収灏卞湴鑴辨晱銆?     */
    public void mask(AuditLogRecord record) {
        if (record == null) {
            return;
        }
        record.setBeforeSnapshot(maskJson(record.getBeforeSnapshot()));
        record.setAfterSnapshot(maskJson(record.getAfterSnapshot()));
    }

    /**
     * 瀵?JSON 瀛楃涓插仛鏁忔劅閿帺鐮侊紱瑙ｆ瀽澶辫触杩斿洖鍘熸枃锛堝睍绀烘椂鍙師鏍锋煡鐪嬶級銆?     */
    public String maskJson(String json) {
        if (json == null || json.isBlank()) {
            return json;
        }
        try {
            Object value = team1.merchant.common.util.JsonUtils.mapper()
                    .readValue(json, Object.class);
            maskValue(value);
            return team1.merchant.common.util.JsonUtils.toJson(value);
        } catch (Exception e) {
            return json;
        }
    }

    @SuppressWarnings("unchecked")
    private void maskValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> mutable = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = String.valueOf(entry.getKey());
                Object entryValue = entry.getValue();
                if (SENSITIVE_KEYS.contains(key) && entryValue != null) {
                    mutable.put(key, maskText(String.valueOf(entryValue)));
                } else {
                    maskValue(entryValue);
                    mutable.put(key, entryValue);
                }
            }
            map.clear();
            ((Map<String, Object>) map).putAll(mutable);
        } else if (value instanceof java.util.List<?> list) {
            for (Object item : list) {
                maskValue(item);
            }
        }
    }

    /**
     * 鎵嬫満鍙?璇佷欢鍙?瀵嗘枃涓€寰嬩笉淇濈暀鍘熸枃锛屽彧淇濈暀鍙鲸璇嗙殑鏈熬鐗囨銆?     */
    private String maskText(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        if (text.length() <= 4) {
            return "******";
        }
        return "******" + text.substring(text.length() - 4);
    }
}


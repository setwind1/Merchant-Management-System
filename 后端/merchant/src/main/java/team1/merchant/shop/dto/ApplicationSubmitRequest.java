package team1.merchant.shop.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 入驻资料提交请求（4.1.2，表 12 四组资料）。
 *
 * <p>身份证号只传输、不落明文：服务端加密后存 {@code merchant_profile.id_card_cipher}。</p>
 */
public record ApplicationSubmitRequest(

        @NotBlank(message = "摊车名称不能为空")
        @Size(max = 64, message = "摊车名称最长 64 字")
        String shopName,

        @NotBlank(message = "经营者姓名不能为空")
        @Size(max = 32, message = "经营者姓名最长 32 字")
        String operatorName,

        @NotBlank(message = "身份证号不能为空")
        @Pattern(regexp = "^\\d{17}[\\dXx]$", message = "身份证号格式不正确")
        String idCard,

        @NotBlank(message = "联系电话不能为空")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "联系电话格式不正确")
        String contactPhone,

        @Size(max = 32)
        String categoryCode,

        @Size(max = 32)
        String areaCode,

        @Size(max = 500, message = "商家简介最长 500 字")
        String intro,

        @Size(max = 255, message = "地址文本过长")
        String address,

        BigDecimal lng,

        BigDecimal lat,

        @Size(max = 100, message = "摊位标识过长")
        String stallMark,

        @Valid
        List<QualificationItem> qualifications
) {

    /**
     * 资质材料一项。
     *
     * @param qualType   ID_CARD_FRONT / ID_CARD_BACK / HEALTH_CERT / FOOD_LICENSE / SMALL_STALL_FILING
     * @param fileId     私有文件 ID（upload_file.id）
     * @param certNo     证件编号
     * @param expireDate 有效期至（健康证、许可证需要）
     */
    public record QualificationItem(
            @NotBlank(message = "资质类型不能为空")
            String qualType,

            @NotNull(message = "资质文件不能为空")
            Long fileId,

            @Size(max = 64)
            String certNo,

            LocalDate expireDate
    ) {
    }
}

package team1.merchant.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 文档配置（SpringDoc 2.6.x）。
 *
 * <p>访问地址：{@code /swagger-ui.html}，OpenAPI 文件：{@code /v3/api-docs}，
 * 可导入 Apifox 做接口调试。</p>
 *
 * <p>令牌方案统一为 Bearer JWT，调试时点右上角 Authorize 填入令牌即可，
 * 与 5.6 的 HS256 令牌一致。</p>
 */
@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME_NAME = "bearerAuth";

    @Bean
    public OpenAPI merchantManagementOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("商户管理系统 API")
                        .version("1.0.0")
                        .description("""
                                流动商户在线点单平台后端接口文档。

                                路径前缀约定：
                                - /api/app/user/**      用户身份接口（角色 USER）
                                - /api/app/merchant/**  商家身份接口（角色 MERCHANT）
                                - /api/admin/**         管理端接口（角色 ADMIN，另做模块权限校验）
                                - /api/auth/**          登录、切换身份、绑定手机号（白名单）
                                - /api/app/common/**    字典、健康检查（白名单）

                                统一响应体 {code, message, data, traceId}，code=0 表示成功；
                                HTTP 状态码只表达传输层语义。
                                """)
                        .contact(new Contact().name("毕业设计 · 商户管理系统")))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME_NAME, new SecurityScheme()
                                .name(SECURITY_SCHEME_NAME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME));
    }
}

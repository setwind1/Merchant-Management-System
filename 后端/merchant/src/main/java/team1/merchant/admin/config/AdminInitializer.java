package team1.merchant.admin.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import team1.merchant.admin.entity.Admin;
import team1.merchant.admin.mapper.AdminMapper;

/**
 * 初始化超级管理员（5.1：管理员账号不开放注册，由系统初始化内置）。
 *
 * <p>建表脚本是纯 DDL，不含初始数据；这里在首次启动、admin 表为空时创建内置账号，
 * 密码从环境变量读取，演示环境可用默认值。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminInitializer implements ApplicationRunner {

    private final AdminMapper adminMapper;
    private final PasswordEncoder passwordEncoder;

    @Value("${admin.init.enabled:true}")
    private boolean enabled;

    @Value("${admin.init.username:admin}")
    private String username;

    @Value("${admin.init.password:admin123456}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        Long count = adminMapper.selectCount(new LambdaQueryWrapper<>());
        if (count != null && count > 0) {
            return;
        }
        Admin admin = new Admin();
        admin.setUsername(username);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setRealName("超级管理员");
        admin.setIsSuper(1);
        admin.setStatus("ENABLED");
        admin.setLoginFailCount(0);
        admin.setTokenVersion(1);
        adminMapper.insert(admin);
        log.warn("已创建内置超级管理员 username={}，请首次登录后立即修改默认密码", username);
    }
}

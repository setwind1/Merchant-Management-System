package team1.merchant.account.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import team1.merchant.account.dto.AdminUserView;
import team1.merchant.account.entity.Account;
import team1.merchant.account.entity.UserProfile;
import team1.merchant.account.enums.AccountStatus;
import team1.merchant.account.mapper.AccountMapper;
import team1.merchant.account.mapper.UserProfileMapper;
import team1.merchant.account.service.AccountService;
import team1.merchant.account.service.UserProfileService;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.crypto.PhoneCryptor;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.security.Role;
import team1.merchant.infra.cache.RedisKeys;
import team1.merchant.infra.cache.RedisService;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 账号服务实现。
 *
 * <p>手机号存储口径见技术设计 4.4.3：{@code phone_cipher} 存 AES-256-GCM 密文，
 * {@code phone_hash} 存 SHA-256 并建唯一索引；查询前先算哈希，加密列不参与 where。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountServiceImpl implements AccountService {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Duration BLOCK_TTL = Duration.ofDays(7);
    private static final int EXPORT_LIMIT = 10000;

    private final AccountMapper accountMapper;
    private final UserProfileService userProfileService;
    private final UserProfileMapper userProfileMapper;
    private final PhoneCryptor phoneCryptor;
    private final RedisService redisService;

    @Override
    public Account findByOpenid(String openid) {
        if (!StringUtils.hasText(openid)) {
            return null;
        }
        return accountMapper.selectOne(new LambdaQueryWrapper<Account>()
                .eq(Account::getOpenid, openid)
                .last("limit 1"));
    }

    @Override
    public Account getById(Long accountId) {
        if (accountId == null) {
            throw new BizException(ErrorCode.ACCOUNT_NOT_FOUND);
        }
        Account account = accountMapper.selectById(accountId);
        if (account == null) {
            throw new BizException(ErrorCode.ACCOUNT_NOT_FOUND);
        }
        return account;
    }

    @Override
    public Account requireActive(Long accountId) {
        Account account = getById(accountId);
        AccountStatus status = AccountStatus.of(account.getStatus());
        if (status == AccountStatus.BANNED) {
            String reason = StringUtils.hasText(account.getStatusReason())
                    ? "账号已被封禁：" + account.getStatusReason() : "账号已被封禁";
            throw new BizException(ErrorCode.ACCOUNT_BANNED, reason);
        }
        if (status == AccountStatus.CLOSED) {
            throw new BizException(ErrorCode.ACCOUNT_NOT_FOUND, "账号已注销");
        }
        return account;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Account createByOpenid(String openid, String unionid) {
        Account account = new Account();
        account.setOpenid(openid);
        account.setUnionid(unionid);
        account.setStatus(AccountStatus.NORMAL.name());
        account.setLastRole(Role.USER.name());
        account.setLastLoginTime(LocalDateTime.now());
        accountMapper.insert(account);

        // 首次建号同时建用户档案：保证“摊主也能点单”（2.1、4.1.1）
        userProfileService.getOrCreate(account.getId());
        log.info("新建账号 accountId={} openid 已登记", account.getId());
        return account;
    }

    @Override
    public void touchLogin(Long accountId, Role role) {
        accountMapper.update(null, new LambdaUpdateWrapper<Account>()
                .eq(Account::getId, accountId)
                .set(Account::getLastLoginTime, LocalDateTime.now())
                .set(Account::getLastRole, role == null ? Role.USER.name() : role.name()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindPhone(Long accountId, String phone) {
        validatePhone(phone);
        if (isPhoneOccupied(phone, accountId)) {
            throw new BizException(ErrorCode.PHONE_BOUND_OTHER);
        }
        try {
            accountMapper.update(null, new LambdaUpdateWrapper<Account>()
                    .eq(Account::getId, accountId)
                    .set(Account::getPhoneCipher, phoneCryptor.encrypt(phone))
                    .set(Account::getPhoneHash, phoneCryptor.hash(phone))
                    .set(Account::getPhoneBindTime, LocalDateTime.now()));
        } catch (DuplicateKeyException e) {
            // 并发绑定同一手机号时由 uk_account_phone_hash 兜底
            throw new BizException(ErrorCode.PHONE_BOUND_OTHER);
        }
    }

    @Override
    public boolean isPhoneBound(Account account) {
        return account != null && StringUtils.hasText(account.getPhoneHash());
    }

    @Override
    public String maskedPhone(Account account) {
        if (account == null) {
            return null;
        }
        String phone = phoneCryptor.decrypt(account.getPhoneCipher());
        return phoneCryptor.mask(phone);
    }

    @Override
    public boolean isPhoneOccupied(String phone, Long excludeAccountId) {
        LambdaQueryWrapper<Account> wrapper = new LambdaQueryWrapper<Account>()
                .eq(Account::getPhoneHash, phoneCryptor.hash(phone));
        if (excludeAccountId != null) {
            wrapper.ne(Account::getId, excludeAccountId);
        }
        Long count = accountMapper.selectCount(wrapper);
        return count != null && count > 0;
    }

    // ===================== 管理端（5.7） =====================

    @Override
    public PageResult<AdminUserView> adminList(String keyword, String status, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? 10 : Math.min(size, 100);
        LambdaQueryWrapper<Account> wrapper = new LambdaQueryWrapper<Account>()
                .eq(StringUtils.hasText(status), Account::getStatus, status)
                .orderByDesc(Account::getCreateTime);
        if (StringUtils.hasText(keyword)) {
            String trimmed = keyword.trim();
            if (PHONE_PATTERN.matcher(trimmed).matches()) {
                wrapper.eq(Account::getPhoneHash, phoneCryptor.hash(trimmed));
            } else {
                List<Long> accountIds = userProfileMapper.selectList(new LambdaQueryWrapper<UserProfile>()
                                .like(UserProfile::getNickname, trimmed)
                                .select(UserProfile::getAccountId))
                        .stream().map(UserProfile::getAccountId).toList();
                if (accountIds.isEmpty()) {
                    return PageResult.empty(pageNo, pageSize);
                }
                wrapper.in(Account::getId, accountIds);
            }
        }
        Page<Account> result = accountMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<Long> ids = result.getRecords().stream().map(Account::getId).toList();
        Map<Long, UserProfile> profiles = new HashMap<>();
        if (!ids.isEmpty()) {
            for (UserProfile profile : userProfileMapper.selectList(
                    new LambdaQueryWrapper<UserProfile>().in(UserProfile::getAccountId, ids))) {
                profiles.put(profile.getAccountId(), profile);
            }
        }
        List<AdminUserView> views = result.getRecords().stream()
                .map(account -> {
                    UserProfile profile = profiles.get(account.getId());
                    return new AdminUserView(
                            account.getId(),
                            profile == null ? null : profile.getNickname(),
                            profile == null ? null : profile.getAvatar(),
                            maskedPhone(account),
                            account.getStatus(),
                            account.getStatusReason(),
                            account.getCreateTime(),
                            account.getLastLoginTime());
                })
                .toList();
        return PageResult.of(views, result.getTotal(), pageNo, pageSize);
    }

    @Override
    public List<AdminUserView> adminExportList(String keyword, String status) {
        LambdaQueryWrapper<Account> wrapper = new LambdaQueryWrapper<Account>()
                .eq(StringUtils.hasText(status), Account::getStatus, status)
                .orderByDesc(Account::getCreateTime)
                .last("limit " + EXPORT_LIMIT);
        if (StringUtils.hasText(keyword)) {
            String trimmed = keyword.trim();
            if (PHONE_PATTERN.matcher(trimmed).matches()) {
                wrapper.eq(Account::getPhoneHash, phoneCryptor.hash(trimmed));
            } else {
                List<Long> accountIds = userProfileMapper.selectList(new LambdaQueryWrapper<UserProfile>()
                                .like(UserProfile::getNickname, trimmed)
                                .select(UserProfile::getAccountId))
                        .stream().map(UserProfile::getAccountId).toList();
                if (accountIds.isEmpty()) {
                    return List.of();
                }
                wrapper.in(Account::getId, accountIds);
            }
        }
        List<Account> accounts = accountMapper.selectList(wrapper);
        return toAdminUserViews(accounts);
    }

    private List<AdminUserView> toAdminUserViews(List<Account> accounts) {
        List<Long> ids = accounts.stream().map(Account::getId).toList();
        Map<Long, UserProfile> profiles = new HashMap<>();
        if (!ids.isEmpty()) {
            for (UserProfile profile : userProfileMapper.selectList(
                    new LambdaQueryWrapper<UserProfile>().in(UserProfile::getAccountId, ids))) {
                profiles.put(profile.getAccountId(), profile);
            }
        }
        return accounts.stream()
                .map(account -> {
                    UserProfile profile = profiles.get(account.getId());
                    return new AdminUserView(
                            account.getId(),
                            profile == null ? null : profile.getNickname(),
                            profile == null ? null : profile.getAvatar(),
                            maskedPhone(account),
                            account.getStatus(),
                            account.getStatusReason(),
                            account.getCreateTime(),
                            account.getLastLoginTime());
                })
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ban(Long accountId, String reason) {
        if (!StringUtils.hasText(reason)) {
            throw new BizException(ErrorCode.REASON_REQUIRED);
        }
        Account account = getById(accountId);
        AccountStatus current = AccountStatus.of(account.getStatus());
        // 状态机：NORMAL → BANNED；CLOSED 不可再封禁，BANNED 不可重复封禁
        if (current != AccountStatus.NORMAL) {
            throw new BizException(ErrorCode.ACCOUNT_STATUS_ILLEGAL,
                    current == AccountStatus.CLOSED ? "账号已注销，不能封禁" : "账号已处于封禁状态");
        }
        int rows = accountMapper.update(null, new LambdaUpdateWrapper<Account>()
                .eq(Account::getId, accountId)
                .eq(Account::getStatus, AccountStatus.NORMAL.name())
                .set(Account::getStatus, AccountStatus.BANNED.name())
                .set(Account::getStatusReason, reason)
                .set(Account::getStatusTime, LocalDateTime.now()));
        if (rows == 0) {
            throw new BizException(ErrorCode.ACCOUNT_STATUS_ILLEGAL, "账号状态已变化，请刷新");
        }
        // 账号级阻断：已签发的令牌在过期前也立即失效（5.7.2）
        redisService.set(RedisKeys.authBlockedAccount(accountId), "1", BLOCK_TTL);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unban(Long accountId) {
        Account account = getById(accountId);
        AccountStatus current = AccountStatus.of(account.getStatus());
        // 状态机：仅 BANNED → NORMAL；CLOSED 不可解封，NORMAL 不可重复解封
        if (current != AccountStatus.BANNED) {
            throw new BizException(ErrorCode.ACCOUNT_STATUS_ILLEGAL,
                    current == AccountStatus.CLOSED ? "账号已注销，不能解封" : "账号当前未被封禁");
        }
        int rows = accountMapper.update(null, new LambdaUpdateWrapper<Account>()
                .eq(Account::getId, accountId)
                .eq(Account::getStatus, AccountStatus.BANNED.name())
                .set(Account::getStatus, AccountStatus.NORMAL.name())
                .set(Account::getStatusReason, null)
                .set(Account::getStatusTime, LocalDateTime.now()));
        if (rows == 0) {
            throw new BizException(ErrorCode.ACCOUNT_STATUS_ILLEGAL, "账号状态已变化，请刷新");
        }
        redisService.delete(RedisKeys.authBlockedAccount(accountId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePhone(Long accountId, String phone) {
        bindPhone(accountId, phone);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long accountId, String reason) {
        if (!StringUtils.hasText(reason)) {
            throw new BizException(ErrorCode.REASON_REQUIRED);
        }
        Account account = getById(accountId);
        AccountStatus current = AccountStatus.of(account.getStatus());
        // 状态机：NORMAL / BANNED → CLOSED；已注销不可重复注销
        if (current == AccountStatus.CLOSED) {
            throw new BizException(ErrorCode.ACCOUNT_STATUS_ILLEGAL, "账号已注销");
        }
        int rows = accountMapper.update(null, new LambdaUpdateWrapper<Account>()
                .eq(Account::getId, accountId)
                .in(Account::getStatus, AccountStatus.NORMAL.name(), AccountStatus.BANNED.name())
                .set(Account::getStatus, AccountStatus.CLOSED.name())
                .set(Account::getStatusReason, reason)
                .set(Account::getStatusTime, LocalDateTime.now()));
        if (rows == 0) {
            throw new BizException(ErrorCode.ACCOUNT_STATUS_ILLEGAL, "账号状态已变化，请刷新");
        }
        redisService.set(RedisKeys.authBlockedAccount(accountId), "1", BLOCK_TTL);
    }

    @Override
    public String decryptPhone(Long accountId) {
        Account account = getById(accountId);
        return phoneCryptor.decrypt(account.getPhoneCipher());
    }

    @Override
    public List<Account> listByIds(java.util.Collection<Long> accountIds) {
        if (accountIds == null || accountIds.isEmpty()) {
            return List.of();
        }
        List<Long> ids = accountIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        return accountMapper.selectList(new LambdaQueryWrapper<Account>().in(Account::getId, ids));
    }

    private void updateStatus(Long accountId, AccountStatus status, String reason) {
        getById(accountId);
        accountMapper.update(null, new LambdaUpdateWrapper<Account>()
                .eq(Account::getId, accountId)
                .set(Account::getStatus, status.name())
                .set(Account::getStatusReason, reason)
                .set(Account::getStatusTime, LocalDateTime.now()));
    }

    private void validatePhone(String phone) {
        if (!StringUtils.hasText(phone) || !PHONE_PATTERN.matcher(phone).matches()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "手机号格式不正确");
        }
    }
}

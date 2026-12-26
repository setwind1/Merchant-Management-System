package team1.merchant.account.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import team1.merchant.account.dto.UpdateProfileRequest;
import team1.merchant.account.entity.UserProfile;
import team1.merchant.account.enums.Gender;
import team1.merchant.account.mapper.UserProfileMapper;
import team1.merchant.account.service.UserProfileService;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;

import java.security.SecureRandom;

/**
 * 用户档案服务实现。
 *
 * <p>默认昵称按表 9 的口径：“微信用户 + 随机四位”；头像缺省由前端使用系统默认图。</p>
 */
@Service
@RequiredArgsConstructor
public class UserProfileServiceImpl implements UserProfileService {

    private static final String DEFAULT_NICKNAME_PREFIX = "微信用户";
    private static final int NICKNAME_RANDOM_BOUND = 10_000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserProfileMapper userProfileMapper;

    @Override
    public UserProfile get(Long accountId) {
        UserProfile profile = userProfileMapper.selectOne(new LambdaQueryWrapper<UserProfile>()
                .eq(UserProfile::getAccountId, accountId)
                .last("limit 1"));
        if (profile == null) {
            throw new BizException(ErrorCode.ACCOUNT_NOT_FOUND);
        }
        return profile;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserProfile getOrCreate(Long accountId) {
        UserProfile profile = userProfileMapper.selectOne(new LambdaQueryWrapper<UserProfile>()
                .eq(UserProfile::getAccountId, accountId)
                .last("limit 1"));
        if (profile != null) {
            return profile;
        }
        UserProfile created = new UserProfile();
        created.setAccountId(accountId);
        created.setNickname(defaultNickname());
        created.setGender(Gender.UNKNOWN.name());
        try {
            userProfileMapper.insert(created);
            return created;
        } catch (DuplicateKeyException e) {
            // 并发首登时由 uk_user_profile_account 兜底，回读已存在的档案
            return get(accountId);
        }
    }

    @Override
    public void update(Long accountId, UpdateProfileRequest request) {
        if (request == null) {
            return;
        }
        UserProfile profile = getOrCreate(accountId);

        if (request.nickname() != null) {
            String nickname = request.nickname().trim();
            if (!StringUtils.hasText(nickname)) {
                throw new BizException(ErrorCode.PARAM_INVALID, "昵称不能为空");
            }
            profile.setNickname(nickname);
        }
        if (request.avatar() != null) {
            profile.setAvatar(request.avatar().trim());
        }
        if (request.gender() != null) {
            profile.setGender(Gender.of(request.gender()).name());
        }
        if (request.commonRemark() != null) {
            String remark = request.commonRemark().trim();
            profile.setCommonRemark(remark.isEmpty() ? null : remark);
        }
        userProfileMapper.updateById(profile);
    }

    @Override
    public java.util.Map<Long, String> nicknames(java.util.Collection<Long> accountIds) {
        java.util.Map<Long, String> names = new java.util.HashMap<>();
        if (accountIds == null || accountIds.isEmpty()) {
            return names;
        }
        java.util.List<Long> ids = accountIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return names;
        }
        for (UserProfile profile : userProfileMapper.selectList(new LambdaQueryWrapper<UserProfile>()
                .in(UserProfile::getAccountId, ids)
                .select(UserProfile::getAccountId, UserProfile::getNickname))) {
            names.put(profile.getAccountId(), profile.getNickname());
        }
        return names;
    }

    private String defaultNickname() {
        return DEFAULT_NICKNAME_PREFIX + String.format("%04d", RANDOM.nextInt(NICKNAME_RANDOM_BOUND));
    }
}

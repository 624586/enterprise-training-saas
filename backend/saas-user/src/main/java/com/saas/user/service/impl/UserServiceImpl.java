package com.saas.user.service.impl;

import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.dto.platform.PlatformRole;
import com.saas.api.dto.platform.PlatformUserDTO;
import com.saas.api.dto.user.UserAuthDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.user.domain.dto.RegisterDTO;
import com.saas.user.domain.po.User;
import com.saas.user.domain.vo.UserVO;
import com.saas.user.mapper.UserMapper;
import com.saas.user.service.IUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户业务实现。
 * <p>用户是跨企业的全局账号，一个手机号对应一个用户。
 * 修改密码或平台角色后，会删除 Redis 中的 JWT 标识（jti），使已签发的令牌立即失效。</p>
 */
@Service
@RequiredArgsConstructor
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements IUserService {

    /** 用户状态：1正常 */
    private static final int STATUS_NORMAL = 1;
    /** 用户状态：0禁用 */
    private static final int STATUS_DISABLED = 0;
    /** 密码最小长度 */
    private static final int MIN_PASSWORD_LENGTH = 6;

    private final StringRedisTemplate redisTemplate;

    @Override
    @Transactional
    public Long register(RegisterDTO dto) {
        long count = lambdaQuery().eq(User::getPhone, dto.getPhone()).count();
        if (count > 0) {
            throw new BizException("手机号已注册");
        }
        User user = new User()
                .setPhone(dto.getPhone())
                .setPassword(BCrypt.hashpw(dto.getPassword()))
                .setName(dto.getName())
                .setStatus(STATUS_NORMAL)
                .setPlatformRole(PlatformRole.NONE);
        save(user);
        return user.getId();
    }

    @Override
    public User getByPhone(String phone) {
        return lambdaQuery().eq(User::getPhone, phone).one();
    }

    @Override
    public UserVO getUserVO(Long id) {
        User user = getById(id);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        UserVO vo = new UserVO();
        BeanUtils.copyProperties(user, vo);
        return vo;
    }

    @Override
    @Transactional
    public boolean resetPassword(Long userId, String password) {
        if (userId == null || password == null || password.trim().length() < MIN_PASSWORD_LENGTH) {
            throw new BizException("新密码至少 6 位");
        }
        User user = getById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        user.setPassword(BCrypt.hashpw(password.trim()));
        boolean updated = updateById(user);

        // 密码变更后使已有 JWT 立即失效，需要重新登录
        revokeTokens(userId);
        return updated;
    }

    @Override
    public UserAuthDTO getAuthInfoByPhone(String phone) {
        User user = getByPhone(phone);
        if (user == null) {
            return null;
        }
        UserAuthDTO dto = new UserAuthDTO();
        dto.setId(user.getId());
        dto.setPhone(user.getPhone());
        dto.setPassword(user.getPassword());
        dto.setName(user.getName());
        dto.setStatus(user.getStatus());
        dto.setPlatformRole(user.getPlatformRole());
        return dto;
    }

    @Override
    public PageDTO<PlatformUserDTO> platformUsers(PageQuery query, String keyword) {
        boolean hasKeyword = StringUtils.hasText(keyword);
        Page<User> page = lambdaQuery()
                .and(hasKeyword, wrapper -> wrapper.like(User::getName, keyword)
                        .or().like(User::getPhone, keyword))
                .orderByDesc(User::getCreateTime)
                .page(new Page<>(query.getPageNo(), query.getPageSize()));

        List<PlatformUserDTO> list = new ArrayList<>();
        for (User user : page.getRecords()) {
            PlatformUserDTO dto = new PlatformUserDTO();
            dto.setId(user.getId());
            dto.setPhone(user.getPhone());
            dto.setName(user.getName());
            dto.setStatus(user.getStatus());
            // 历史数据可能没有平台角色，统一按 NONE 返回
            dto.setPlatformRole(user.getPlatformRole() == null ? PlatformRole.NONE : user.getPlatformRole());
            dto.setCreateTime(user.getCreateTime());
            list.add(dto);
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    @Override
    @Transactional
    public boolean updatePlatformRole(Long userId, String platformRole) {
        if (!PlatformRole.isValid(platformRole)) {
            throw new BizException("平台角色仅支持 NONE、PLATFORM_OPS、PLATFORM_ADMIN");
        }
        User user = getById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }

        // 降级超级管理员前，确保系统中至少还保留一个超级管理员
        boolean demotingAdmin = PlatformRole.PLATFORM_ADMIN.equals(user.getPlatformRole())
                && !PlatformRole.PLATFORM_ADMIN.equals(platformRole);
        if (demotingAdmin) {
            Long adminCount = lambdaQuery().eq(User::getPlatformRole, PlatformRole.PLATFORM_ADMIN).count();
            if (adminCount != null && adminCount <= 1) {
                throw new BizException("至少保留一个平台超级管理员");
            }
        }

        user.setPlatformRole(platformRole);
        boolean updated = updateById(user);
        // 角色变更后使已有令牌失效，让新权限立即生效
        revokeTokens(userId);
        return updated;
    }

    /**
     * 平台端启用或禁用全局账号。
     * <p>用户是跨企业的全局账号，禁用后该账号在所属企业内都无法登录；同时删除 JWT 标识，
     * 让已登录的会话立即失效。禁用最后一个可用的平台超级管理员会被拒绝，避免平台失去管理入口。</p>
     */
    @Override
    @Transactional
    public boolean updateUserStatus(Long userId, Integer status) {
        if (status == null || (status != STATUS_NORMAL && status != STATUS_DISABLED)) {
            throw new BizException("用户状态仅支持0禁用、1正常");
        }
        User user = getById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }

        boolean disablingAdmin = status == STATUS_DISABLED
                && PlatformRole.PLATFORM_ADMIN.equals(user.getPlatformRole());
        if (disablingAdmin) {
            Long usableAdminCount = lambdaQuery()
                    .eq(User::getPlatformRole, PlatformRole.PLATFORM_ADMIN)
                    .eq(User::getStatus, STATUS_NORMAL)
                    .count();
            if (usableAdminCount != null && usableAdminCount <= 1) {
                throw new BizException("至少保留一个可用的平台超级管理员");
            }
        }

        user.setStatus(status);
        boolean updated = updateById(user);
        if (status == STATUS_DISABLED) {
            // 禁用后必须让旧令牌立即失效，否则已登录用户仍可继续访问
            revokeTokens(userId);
        }
        return updated;
    }

    /** 删除用户的 JWT 标识，使其已签发的令牌失效。 */
    private void revokeTokens(Long userId) {
        redisTemplate.delete("auth:jti:" + userId);
    }
}

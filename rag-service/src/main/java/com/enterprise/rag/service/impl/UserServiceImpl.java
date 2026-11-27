package com.enterprise.rag.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.enterprise.rag.common.constant.CommonConstants;
import com.enterprise.rag.framework.common.exception.BusinessException;
import com.enterprise.rag.common.utils.CacheUtil;
import com.enterprise.rag.framework.security.core.JwtTokenService;
import com.enterprise.rag.domain.dto.LoginDTO;
import com.enterprise.rag.domain.entity.SysUser;
import com.enterprise.rag.domain.vo.LoginVO;
import com.enterprise.rag.mapper.SysUserMapper;
import com.enterprise.rag.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import jakarta.annotation.Resource;
import java.util.concurrent.TimeUnit;

/**
 * 用户服务实现
 */
@Slf4j
@Service
public class UserServiceImpl implements UserService {

    @Resource
    private SysUserMapper sysUserMapper;

    @Resource
    private CacheUtil cacheUtil;

    @Resource
    private JwtTokenService jwtTokenService;

    @Override
    public LoginVO login(LoginDTO dto) {
        SysUser user = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>()
                        .eq(SysUser::getUsername, dto.getUsername())
        );

        if (user == null) {
            throw new BusinessException(1009, "用户不存在");
        }

        String encryptedPassword = DigestUtils.md5DigestAsHex(dto.getPassword().getBytes());
        if (!encryptedPassword.equals(user.getPassword())) {
            throw new BusinessException(1010, "密码错误");
        }

        if (user.getStatus() != 1) {
            throw new BusinessException(1013, "用户已被禁用");
        }

        String token = jwtTokenService.generateToken(user.getId(), user.getUsername());

        // 缓存 token
        cacheUtil.set(CommonConstants.USER_TOKEN_CACHE + user.getId(), token,
                jwtTokenService.getExpireTime(), TimeUnit.MILLISECONDS);

        LoginVO vo = new LoginVO();
        vo.setToken(token);
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());

        log.info("User login: userId={}, username={}", user.getId(), user.getUsername());
        return vo;
    }

    @Override
    public void logout(String token) {
        try {
            Long userId = jwtTokenService.getLoginUser(token).getUserId();
            cacheUtil.delete(CommonConstants.USER_TOKEN_CACHE + userId);
            log.info("User logout: userId={}", userId);
        } catch (Exception e) {
            log.warn("Logout failed: {}", e.getMessage());
        }
    }
}

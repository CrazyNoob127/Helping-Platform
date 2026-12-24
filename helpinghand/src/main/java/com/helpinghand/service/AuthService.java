package com.helpinghand.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.helpinghand.common.BusinessException;
import com.helpinghand.common.TokenStore;
import com.helpinghand.dto.LoginRequest;
import com.helpinghand.dto.LoginResponse;
import com.helpinghand.entity.SysUser;
import com.helpinghand.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 登录认证：演示项目使用账号 + 明文密码校验，登录成功后发放 token。
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper userMapper;
    private final TokenStore tokenStore;

    public LoginResponse login(LoginRequest request) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getAccount, request.getAccount().trim()));
        if (user == null || !user.getPassword().equals(request.getPassword())) {
            throw new BusinessException("auth.badCredentials");
        }
        if ("冻结".equals(user.getStatus())) {
            throw new BusinessException("auth.accountFrozen");
        }
        String token = tokenStore.issue(user.getId());
        return new LoginResponse(
                token,
                user.getId(),
                user.getAccount(),
                user.getName(),
                user.getAvatar(),
                "管理员".equals(user.getRole()) ? "admin" : "user"
        );
    }

    public void logout(String token) {
        tokenStore.revoke(token);
    }
}

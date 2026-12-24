package com.helpinghand.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.helpinghand.common.BusinessException;
import com.helpinghand.common.TokenStore;
import com.helpinghand.dto.LoginRequest;
import com.helpinghand.dto.LoginResponse;
import com.helpinghand.dto.SessionStatus;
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

    /**
     * 校验前端持有的 token 是否仍然有效（服务重启、退出登录后 token 会失效）。
     * 供路由守卫判断登录态，避免仅凭本地 account 就放行。
     */
    public SessionStatus session(String token) {
        if (token == null || token.isBlank()) {
            return SessionStatus.invalid();
        }
        String userId = tokenStore.resolve(token.trim());
        if (userId == null) {
            return SessionStatus.invalid();
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null || "冻结".equals(user.getStatus())) {
            return SessionStatus.invalid();
        }
        return new SessionStatus(
                true,
                user.getId(),
                user.getAccount(),
                user.getName(),
                user.getAvatar(),
                "管理员".equals(user.getRole()) ? "admin" : "user"
        );
    }
}

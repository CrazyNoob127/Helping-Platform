package com.helpinghand.common;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 极简 token 存储：登录后生成 token，服务重启后失效，适合课程演示。
 */
@Component
public class TokenStore {

    private final Map<String, String> tokenToUserId = new ConcurrentHashMap<>();

    public String issue(String userId) {
        String token = "hh_" + UUID.randomUUID().toString().replace("-", "");
        tokenToUserId.put(token, userId);
        return token;
    }

    public String resolve(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return tokenToUserId.get(token);
    }

    public void revoke(String token) {
        if (token != null) {
            tokenToUserId.remove(token);
        }
    }
}

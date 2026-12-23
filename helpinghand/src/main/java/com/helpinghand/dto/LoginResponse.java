package com.helpinghand.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {

    private String token;

    private String userId;

    private String account;

    private String nickname;

    private String avatar;

    /** user / admin，供前端区分入口 */
    private String role;
}

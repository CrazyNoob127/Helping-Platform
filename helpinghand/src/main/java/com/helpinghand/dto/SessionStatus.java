package com.helpinghand.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "登录态校验结果")
public class SessionStatus {

    @Schema(description = "token 是否有效")
    private boolean valid;

    @Schema(description = "用户 ID（无效时为空串）")
    private String userId;

    @Schema(description = "登录账号（无效时为空串）")
    private String account;

    @Schema(description = "昵称（无效时为空串）")
    private String nickname;

    @Schema(description = "头像（无效时为空串）")
    private String avatar;

    @Schema(description = "角色：user / admin（无效时为空串）")
    private String role;

    public static SessionStatus invalid() {
        return new SessionStatus(false, "", "", "", "", "");
    }
}
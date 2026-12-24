package com.helpinghand.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 注册请求体：独立 DTO，避免直接反序列化 SysUser（其 password 字段为 @JsonIgnore，会被 Jackson 忽略导致注册时密码为空）。
 */
@Data
@Schema(description = "注册请求")
public class RegisterRequest {

    @Schema(description = "登录账号（3–20 位字母、数字或下划线）")
    private String account;

    @Schema(description = "登录密码（6–20 位）")
    private String password;

    @Schema(description = "昵称（2–20 个字符，选填，默认使用账号）")
    private String name;

    @Schema(description = "手机号（选填，11 位大陆手机号）")
    private String phone;

    @Schema(description = "所在社区（选填，默认阳光社区）")
    private String community;
}
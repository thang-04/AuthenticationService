package com.thangnd.authenticationservice.dto;

import jakarta.validation.constraints.Size;

/** Dữ liệu cập nhật profile của người dùng hiện tại. */
public record UpdateProfileRequest(
        @Size(max = 255) String fullName,
        @Size(max = 30) String phone,
        @Size(max = 512) String avatarUrl) {
}

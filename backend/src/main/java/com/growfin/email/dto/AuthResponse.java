
package com.growfin.email.dto;

public record AuthResponse(
        String accessToken,
        String tokenType
) {}

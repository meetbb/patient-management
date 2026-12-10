package com.sunbreathingcode.auth_service.dto;

import lombok.AllArgsConstructor;

@AllArgsConstructor
public class LoginResponseDTO {
    private final String token;

    public String getToken() {
        return token;
    }
}

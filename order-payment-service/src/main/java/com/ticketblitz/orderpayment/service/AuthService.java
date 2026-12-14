package com.ticketblitz.orderpayment.service;

import com.ticketblitz.orderpayment.dto.AuthDtos;

import java.util.UUID;

public interface AuthService {

    AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request);

    AuthDtos.AuthResponse login(AuthDtos.LoginRequest request);

    AuthDtos.UserProfileResponse getProfile(UUID userId);
}

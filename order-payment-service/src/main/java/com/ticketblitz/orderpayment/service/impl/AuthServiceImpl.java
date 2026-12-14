package com.ticketblitz.orderpayment.service.impl;

import com.ticketblitz.common.exception.BusinessException;
import com.ticketblitz.common.exception.ErrorCode;
import com.ticketblitz.common.exception.ResourceNotFoundException;
import com.ticketblitz.orderpayment.domain.User;
import com.ticketblitz.orderpayment.domain.UserRole;
import com.ticketblitz.orderpayment.domain.Wallet;
import com.ticketblitz.orderpayment.dto.AuthDtos;
import com.ticketblitz.orderpayment.repository.UserRepository;
import com.ticketblitz.orderpayment.repository.WalletRepository;
import com.ticketblitz.orderpayment.security.JwtTokenProvider;
import com.ticketblitz.orderpayment.security.PasswordHasher;
import com.ticketblitz.orderpayment.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final PasswordHasher passwordHasher;
    private final JwtTokenProvider jwtTokenProvider;

    @Override
    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new BusinessException(ErrorCode.CONFLICT, "Email is already registered");
        }

        User user = userRepository.save(User.builder()
                .id(UUID.randomUUID())
                .email(normalizedEmail)
                .passwordHash(passwordHasher.hash(request.getPassword()))
                .fullName(request.getFullName().trim())
                .phone(request.getPhone() != null ? request.getPhone().trim() : null)
                .role(UserRole.USER)
                .build());

        walletRepository.save(Wallet.builder()
                .id(UUID.randomUUID())
                .userId(user.getId())
                .balance(BigDecimal.ZERO.setScale(2))
                .currency("VND")
                .build());

        return buildAuthResponse(user);
    }

    @Override
    @Transactional(readOnly = true)
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "Invalid email or password"));

        if (!passwordHasher.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "Invalid email or password");
        }

        return buildAuthResponse(user);
    }

    @Override
    @Transactional(readOnly = true)
    public AuthDtos.UserProfileResponse getProfile(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
        return toProfile(user);
    }

    private AuthDtos.AuthResponse buildAuthResponse(User user) {
        String token = jwtTokenProvider.generateToken(user);
        return AuthDtos.AuthResponse.builder()
                .accessToken(token)
                .tokenType("Bearer")
                .expiresInMs(jwtTokenProvider.getExpirationMs())
                .user(toProfile(user))
                .build();
    }

    private AuthDtos.UserProfileResponse toProfile(User user) {
        return AuthDtos.UserProfileResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .role(user.getRole())
                .build();
    }
}

package com.fitnessai.user.service;

import com.fitnessai.user.dto.AuthDtos.AuthResponse;
import com.fitnessai.user.dto.AuthDtos.DeleteAccountRequest;
import com.fitnessai.user.dto.AuthDtos.PasswordChangeRequest;
import com.fitnessai.user.dto.AuthDtos.LoginRequest;
import com.fitnessai.user.dto.AuthDtos.RegisterRequest;
import com.fitnessai.user.dto.AuthDtos.UserResponse;
import com.fitnessai.user.exception.ApiException;
import com.fitnessai.user.model.Role;
import com.fitnessai.user.model.User;
import com.fitnessai.user.repository.UserRepository;
import com.fitnessai.user.security.JwtTokenService;
import com.fitnessai.user.security.TokenRevocationStore;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService tokens;
    private final TokenRevocationStore revocations;
    private final UserEventPublisher events;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder, JwtTokenService tokens,
                       TokenRevocationStore revocations, UserEventPublisher events) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.revocations = revocations;
        this.events = events;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (users.existsByUsername(req.username())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Username already in use.");
        }
        User user;
        try {
            user = users.saveAndFlush(new User(req.username(), req.email(), req.name(),
                    passwordEncoder.encode(req.password())));
        } catch (DataIntegrityViolationException e) {
            // Lost a race with a concurrent registration for the same username.
            throw new ApiException(HttpStatus.BAD_REQUEST, "Username already in use.");
        }
        return authResponse(user);
    }

    public AuthResponse login(LoginRequest req) {
        User user = users.findByUsername(req.username())
                .filter(u -> passwordEncoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid username or password."));
        return authResponse(user);
    }

    public void logout(Jwt jwt) {
        revocations.revoke(jwt.getId(), jwt.getExpiresAt());
    }

    @Transactional
    public void changePassword(long userId, PasswordChangeRequest req) {
        User user = find(userId);
        if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        if (passwordEncoder.matches(req.newPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The new password must be different from the current one.");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
    }

    /**
     * A user deleting their own account: re-check the password, refuse to remove the last admin,
     * then delete, revoke this token and announce it so every service drops the user's data.
     */
    @Transactional
    public void deleteSelf(Jwt jwt, DeleteAccountRequest req) {
        long userId = Long.parseLong(jwt.getSubject());
        User user = find(userId);
        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password is incorrect.");
        }
        if (user.getRole() == Role.ADMIN && users.countByRole(Role.ADMIN) <= 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "You are the only admin. Make another user an admin before deleting your account.");
        }
        users.delete(user);
        revocations.revoke(jwt.getId(), jwt.getExpiresAt());
        events.userDeleted(userId);
    }

    public UserResponse me(long userId) {
        return UserResponse.from(find(userId));
    }

    private User find(long id) {
        return users.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
    }

    private AuthResponse authResponse(User user) {
        return new AuthResponse(tokens.issue(user), "bearer", tokens.expirySeconds(), user.getId(),
                user.getUsername(), user.getEmail(), user.getRole().name().toLowerCase());
    }
}

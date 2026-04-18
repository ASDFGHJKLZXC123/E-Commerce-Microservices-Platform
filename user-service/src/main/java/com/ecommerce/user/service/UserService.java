package com.ecommerce.user.service;

import com.ecommerce.common.exceptions.ConflictException;
import com.ecommerce.common.exceptions.NotFoundException;
import com.ecommerce.common.exceptions.UnauthorizedException;
import com.ecommerce.common.security.JwtService;
import com.ecommerce.common.util.HashUtil;
import com.ecommerce.user.domain.*;
import com.ecommerce.user.dto.*;
import com.ecommerce.user.event.UserEventPublisher;
import com.ecommerce.user.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class UserService {
    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final RoleRepository roles;
    private final AddressRepository addresses;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordResetTokenRepository resetTokens;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final UserEventPublisher publisher;

    public UserService(UserRepository users, RoleRepository roles, AddressRepository addresses,
                       RefreshTokenRepository refreshTokens, PasswordResetTokenRepository resetTokens,
                       PasswordEncoder encoder, JwtService jwt, UserEventPublisher publisher) {
        this.users = users;
        this.roles = roles;
        this.addresses = addresses;
        this.refreshTokens = refreshTokens;
        this.resetTokens = resetTokens;
        this.encoder = encoder;
        this.jwt = jwt;
        this.publisher = publisher;
    }

    @Transactional
    public UserResponse register(RegisterRequest req) {
        if (users.existsByEmailIgnoreCase(req.email())) {
            throw new ConflictException("EMAIL_ALREADY_EXISTS", "Email is already registered");
        }
        Role customerRole = roles.findByName("CUSTOMER")
                .orElseThrow(() -> new IllegalStateException("CUSTOMER role missing"));

        User u = new User();
        u.setEmail(req.email().toLowerCase());
        u.setPasswordHash(encoder.encode(req.password()));
        u.setFirstName(req.firstName());
        u.setLastName(req.lastName());
        u.setRoles(Set.of(customerRole));

        u = users.save(u);
        publisher.publishUserRegistered(u.getId().toString(), u.getEmail(), u.getFirstName());
        log.info("Registered user {}", u.getId());
        return UserResponse.from(u);
    }

    @Transactional
    public TokenResponse login(LoginRequest req) {
        User u = users.findByEmailIgnoreCase(req.email())
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        if (u.getStatus() != User.Status.ACTIVE) {
            throw new UnauthorizedException("Account is not active");
        }
        if (!encoder.matches(req.password(), u.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }
        return issueTokens(u);
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public TokenResponse refresh(String refreshToken) {
        var claims = parseRefresh(refreshToken);
        String userId = claims.getSubject();

        var optional = refreshTokens.findByTokenHash(HashUtil.sha256(refreshToken));
        if (optional.isEmpty()) {
            // potential token theft → revoke all user's tokens as defense
            refreshTokens.revokeAllForUser(UUID.fromString(userId));
            throw new UnauthorizedException("Invalid refresh token");
        }
        RefreshToken stored = optional.get();
        if (stored.isRevoked()) {
            refreshTokens.revokeAllForUser(stored.getUserId());
            throw new UnauthorizedException("Refresh token already used — all sessions revoked");
        }
        if (stored.getExpiresAt().isBefore(Instant.now())) {
            throw new UnauthorizedException("Refresh token expired");
        }

        stored.setRevoked(true);
        refreshTokens.save(stored);

        User u = users.findById(stored.getUserId())
                .orElseThrow(() -> new UnauthorizedException("User not found"));
        return issueTokens(u);
    }

    private io.jsonwebtoken.Claims parseRefresh(String refreshToken) {
        try {
            var claims = jwt.parse(refreshToken);
            if (!"refresh".equals(claims.get("type"))) {
                throw new UnauthorizedException("Not a refresh token");
            }
            return claims;
        } catch (Exception e) {
            throw new UnauthorizedException("Invalid refresh token");
        }
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokens.findByTokenHash(HashUtil.sha256(refreshToken))
                .ifPresent(t -> {
                    t.setRevoked(true);
                    refreshTokens.save(t);
                });
    }

    @Transactional(readOnly = true)
    public UserResponse getById(UUID id) {
        return users.findById(id).map(UserResponse::from)
                .orElseThrow(() -> new NotFoundException("User not found"));
    }

    @Transactional
    public UserResponse updateProfile(UUID id, UpdateProfileRequest req) {
        User u = users.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
        if (req.firstName() != null) u.setFirstName(req.firstName());
        if (req.lastName() != null) u.setLastName(req.lastName());
        if (req.phone() != null) u.setPhone(req.phone());
        return UserResponse.from(users.save(u));
    }

    @Transactional
    public AddressResponse addAddress(UUID userId, AddressRequest req) {
        Address a = new Address();
        a.setUserId(userId);
        a.setLine1(req.line1());
        a.setLine2(req.line2());
        a.setCity(req.city());
        a.setState(req.state());
        a.setPostalCode(req.postalCode());
        a.setCountry(req.country().toUpperCase());
        a.setDefault(req.makeDefault());
        if (req.makeDefault()) {
            addresses.findByUserIdOrderByCreatedAtDesc(userId).forEach(x -> {
                if (x.isDefault()) {
                    x.setDefault(false);
                    addresses.save(x);
                }
            });
        }
        return AddressResponse.from(addresses.save(a));
    }

    @Transactional
    public void removeAddress(UUID userId, UUID addressId) {
        Address a = addresses.findById(addressId)
                .orElseThrow(() -> new NotFoundException("Address not found"));
        if (!a.getUserId().equals(userId)) {
            throw new NotFoundException("Address not found");
        }
        addresses.delete(a);
    }

    @Transactional(readOnly = true)
    public List<AddressResponse> listAddresses(UUID userId) {
        return addresses.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(AddressResponse::from).toList();
    }

    @Transactional
    public void requestPasswordReset(String email) {
        users.findByEmailIgnoreCase(email).ifPresent(u -> {
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            String token = HexFormat.of().formatHex(bytes);

            PasswordResetToken prt = new PasswordResetToken();
            prt.setTokenHash(HashUtil.sha256(token));
            prt.setUserId(u.getId());
            prt.setExpiresAt(Instant.now().plusSeconds(900));
            resetTokens.save(prt);

            publisher.publishPasswordResetRequested(u.getId().toString(), u.getEmail(), token);
            log.info("Generated password reset token for user {}", u.getId());
        });
    }

    @Transactional
    public void completePasswordReset(String token, String newPassword) {
        PasswordResetToken prt = resetTokens.findById(HashUtil.sha256(token))
                .orElseThrow(() -> new UnauthorizedException("Invalid or expired reset token"));
        if (prt.isUsed() || prt.getExpiresAt().isBefore(Instant.now())) {
            throw new UnauthorizedException("Invalid or expired reset token");
        }
        prt.setUsed(true);
        resetTokens.save(prt);
        users.updatePasswordHash(prt.getUserId(), encoder.encode(newPassword));
        refreshTokens.revokeAllForUser(prt.getUserId());
        log.info("Password reset completed for user {}", prt.getUserId());
    }

    // ---------------- internal ----------------

    private TokenResponse issueTokens(User u) {
        List<String> roleNames = u.getRoles().stream().map(Role::getName).toList();
        String access = jwt.generateAccessToken(u.getId().toString(), u.getEmail(), roleNames);

        String tokenId = UUID.randomUUID().toString();
        String refresh = jwt.generateRefreshToken(u.getId().toString(), tokenId);

        RefreshToken rt = new RefreshToken();
        rt.setUserId(u.getId());
        rt.setTokenHash(HashUtil.sha256(refresh));
        rt.setExpiresAt(Instant.now().plus(jwt.refreshTtl()));
        refreshTokens.save(rt);

        return TokenResponse.bearer(access, refresh, jwt.accessTtl().toSeconds());
    }
}

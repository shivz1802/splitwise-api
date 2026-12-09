package com.splitwise.auth;

import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.splitwise.auth.AuthDtos.LoginRequest;
import com.splitwise.auth.AuthDtos.RegisterRequest;
import com.splitwise.auth.AuthDtos.TokenResponse;
import com.splitwise.common.ApiException;
import com.splitwise.user.User;
import com.splitwise.user.UserRepository;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    @Transactional
    public TokenResponse register(RegisterRequest req) {
        String email = normalize(req.email());
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("Email already registered");
        }
        // saveAndFlush so a concurrent duplicate trips the unique index HERE (-> 409), not at commit.
        // The exists-check above is a friendly fast path; the unique index is the real guarantee.
        User user = users.saveAndFlush(new User(email, req.displayName().trim(), encoder.encode(req.password())));
        return tokenFor(user);
    }

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest req) {
        // Same error for "no such user" and "wrong password" so attackers cannot enumerate accounts.
        User user = users.findByEmail(normalize(req.email()))
                .filter(u -> encoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));
        return tokenFor(user);
    }

    private TokenResponse tokenFor(User user) {
        return new TokenResponse(jwt.issue(user.getId()), "Bearer", jwt.getTtl().toSeconds());
    }

    static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}

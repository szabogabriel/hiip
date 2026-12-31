package com.hiip.datastorage.service.controller;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import com.hiip.datastorage.dto.JwtResponse;
import com.hiip.datastorage.dto.UserRequest;
import com.hiip.datastorage.entity.User;
import com.hiip.datastorage.repository.UserRepository;
import com.hiip.datastorage.security.JwtUtil;
import com.hiip.datastorage.service.EmailService;
import com.hiip.datastorage.service.authentication.AccountLockoutService;
import com.hiip.datastorage.service.authentication.CustomUserDetailsService;
import com.hiip.datastorage.service.authentication.PasswordResetService;
import com.hiip.datastorage.service.authentication.RefreshTokenService;
import com.hiip.datastorage.service.authentication.TokenRevocationService;
import com.hiip.datastorage.service.authentication.UserService;

/**
 * Facade service for authentication operations.
 * This service acts as a coordinator between the controller and various business services,
 * handling the orchestration of authentication, password reset, and account lockout logic.
 */
@Service
public class AuthFacadeService {

    private static final Logger logger = LoggerFactory.getLogger(AuthFacadeService.class);

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Autowired
    private AccountLockoutService accountLockoutService;

    @Autowired
    private PasswordResetService passwordResetService;

    @Autowired
    private EmailService emailService;

    @Autowired
    private UserService userService;

    @Autowired
    private TokenRevocationService tokenRevocationService;

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private UserRepository userRepository;

    @Value("${hiip.jwt.expiration}")
    private Long jwtExpiration;

    /**
     * Authenticate user with username and password.
     * Handles account lockout logic and failed login attempts.
     * 
     * @param username the username
     * @param password the password
     * @return map containing either success data (JwtResponse) or error information
     */
    public Map<String, Object> authenticateUser(String username, String password) {
        Map<String, Object> result = new HashMap<>();
        
        // Check if account is locked
        if (accountLockoutService.isAccountLocked(username)) {
            long remainingMinutes = accountLockoutService.getRemainingLockoutTimeMinutes(username);
            result.put("status", "LOCKED");
            result.put("error", "Account is locked due to too many failed login attempts");
            result.put("remainingLockoutMinutes", remainingMinutes);
            result.put("httpStatus", 423); // 423 Locked
            return result;
        }
        
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, password)
            );
            
            // Record successful login (resets failed attempts)
            accountLockoutService.recordSuccessfulLogin(username);
            
            final UserDetails userDetails = userDetailsService.loadUserByUsername(username);
            final String accessToken = jwtUtil.generateToken(userDetails);
            final String refreshToken = jwtUtil.generateRefreshToken(userDetails);
            refreshTokenService.register(refreshToken, userDetails.getUsername());

            JwtResponse jwtResponse = new JwtResponse(
                    accessToken,
                    refreshToken,
                    jwtExpiration / 1000, // Convert to seconds
                    userDetails.getUsername()
            );
            
            result.put("status", "SUCCESS");
            result.put("jwtResponse", jwtResponse);
            result.put("httpStatus", 200);
            
        } catch (BadCredentialsException e) {
            // Record failed login attempt
            accountLockoutService.recordFailedLoginAttempt(username);
            
            int failedAttempts = accountLockoutService.getFailedLoginAttempts(username);
            result.put("status", "INVALID_CREDENTIALS");
            result.put("error", "Invalid credentials");
            result.put("failedAttempts", failedAttempts);
            
            // Check if account is now locked after this attempt
            if (accountLockoutService.isAccountLocked(username)) {
                long remainingMinutes = accountLockoutService.getRemainingLockoutTimeMinutes(username);
                result.put("accountLocked", true);
                result.put("remainingLockoutMinutes", remainingMinutes);
                result.put("httpStatus", 423); // 423 Locked
            } else {
                result.put("httpStatus", 401);
            }
        }
        
        return result;
    }

    /**
     * Refresh JWT tokens using a refresh token.
     * 
     * @param refreshToken the refresh token
     * @return map containing either success data (JwtResponse) or error information
     */
    public Map<String, Object> refreshToken(String refreshToken) {
        Map<String, Object> result = new HashMap<>();
        
        if (refreshToken == null || !jwtUtil.validateRefreshToken(refreshToken)) {
            result.put("status", "INVALID_TOKEN");
            result.put("error", "Invalid refresh token");
            result.put("httpStatus", 401);
            return result;
        }

        try {
            String username = jwtUtil.extractUsername(refreshToken);
            UserDetails userDetails = userDetailsService.loadUserByUsername(username);
            User user = userRepository.findByUsername(username).orElse(null);
            if (user == null || !Boolean.TRUE.equals(user.getIsActive())) {
                throw new IllegalArgumentException("User is inactive");
            }
            if (user.getPasswordChangedAt() != null) {
                java.time.LocalDateTime issuedAt = jwtUtil.extractIssuedAt(refreshToken)
                        .toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime();
                if (issuedAt.isBefore(user.getPasswordChangedAt().minusSeconds(1))) {
                    throw new IllegalArgumentException("Refresh token predates password change");
                }
            }
            if (!refreshTokenService.rotate(refreshToken, username)) {
                throw new IllegalArgumentException("Refresh token is revoked or unknown");
            }

            String newAccessToken = jwtUtil.generateToken(userDetails);
            String newRefreshToken = jwtUtil.generateRefreshToken(userDetails);
            refreshTokenService.register(newRefreshToken, username);

            JwtResponse jwtResponse = new JwtResponse(
                    newAccessToken,
                    newRefreshToken,
                    jwtExpiration / 1000,
                    userDetails.getUsername()
            );
            
            result.put("status", "SUCCESS");
            result.put("jwtResponse", jwtResponse);
            result.put("httpStatus", 200);
            
        } catch (Exception e) {
            result.put("status", "INVALID_TOKEN");
            result.put("error", "Invalid refresh token");
            result.put("httpStatus", 401);
        }
        
        return result;
    }

    /**
     * Request a password reset token for a user.
     * 
     * @param usernameOrEmail the username or email
     * @return map containing the result of the operation
     */
    public Map<String, Object> requestPasswordReset(String usernameOrEmail) {
        Map<String, Object> result = new HashMap<>();
        
        String token = passwordResetService.createPasswordResetToken(usernameOrEmail);
        
        if (token == null) {
            // Don't reveal whether the user exists or not for security reasons
            result.put("status", "SUCCESS");
            result.put("message", "If a user with that email/username exists, a password reset link has been sent");
            result.put("httpStatus", 200);
            return result;
        }
        
        // Send email with reset link
        emailService.sendPasswordResetEmail(
                usernameOrEmail,
                token,
                "/api/v1/auth/password-reset/confirm?token=" + token // In real app, this would be a full URL
        );
        
        result.put("status", "SUCCESS");
        result.put("message", "Password reset token generated");
        result.put("httpStatus", 200);
        
        return result;
    }

    /**
     * Confirm password reset with token and new password.
     * 
     * @param token the reset token
     * @param newPassword the new password
     * @return map containing the result of the operation
     */
    public Map<String, Object> confirmPasswordReset(String token, String newPassword) {
        Map<String, Object> result = new HashMap<>();
        
        User user = passwordResetService.validatePasswordResetToken(token);
        
        if (user == null) {
            result.put("status", "INVALID_TOKEN");
            result.put("error", "Invalid or expired password reset token");
            result.put("httpStatus", 400);
            return result;
        }
        
        try {
            // Reset the password using UserService (which will include validation)
            UserRequest userRequest = new UserRequest();
            userRequest.setUsername(user.getUsername());
            userRequest.setPassword(newPassword);
            userRequest.setEmail(user.getEmail());
            userRequest.setIsAdmin(user.getIsAdmin());
            userRequest.setIsActive(user.getIsActive());
            
            userService.updateUser(user.getId(), userRequest);
            
            // Mark token as used
            passwordResetService.usePasswordResetToken(token);
            
            // Reset any account lockout
            accountLockoutService.unlockAccount(user.getUsername());
            
            result.put("status", "SUCCESS");
            result.put("message", "Password reset successfully");
            result.put("httpStatus", 200);
            
        } catch (IllegalArgumentException e) {
            result.put("status", "VALIDATION_ERROR");
            result.put("error", e.getMessage());
            result.put("httpStatus", 400);
        }
        
        return result;
    }

    /**
     * Validate a password reset token.
     * 
     * @param token the reset token
     * @return map containing validation result
     */
    public Map<String, Object> validatePasswordResetToken(String token) {
        Map<String, Object> result = new HashMap<>();
        
        User user = passwordResetService.validatePasswordResetToken(token);
        
        if (user == null) {
            result.put("valid", false);
            result.put("error", "Invalid or expired token");
            result.put("httpStatus", 400);
            return result;
        }
        
        long remainingHours = passwordResetService.getRemainingTimeHours(token);
        
        result.put("valid", true);
        result.put("username", user.getUsername());
        result.put("remainingHours", remainingHours);
        result.put("httpStatus", 200);
        
        return result;
    }

    /**
     * Logout user.
     * Revokes the JWT token by adding it to the blacklist.
     * 
     * @param request the HTTP request containing the JWT token in the Authorization header
     * @return map containing the result of the operation
     */
    public Map<String, Object> logoutUser(HttpServletRequest request, String refreshToken) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            // Extract token from Authorization header
            String requestTokenHeader = request.getHeader("Authorization");
            logger.info("Logout attempt - Authorization header present: {}", requestTokenHeader != null);
            
            if (requestTokenHeader != null && requestTokenHeader.startsWith("Bearer ")) {
                String jwtToken = requestTokenHeader.substring(7);
                String username = jwtUtil.extractUsername(jwtToken);
                
                logger.info("Logout - Extracted username: {}", username);
                
                // Calculate token expiration time
                LocalDateTime expirationDate = LocalDateTime.now().plusSeconds(jwtExpiration / 1000);
                
                // Add token to blacklist
                tokenRevocationService.revokeToken(jwtToken, username, expirationDate);
                
                // Revoke all refresh tokens for the user
                refreshTokenService.revokeAllForUser(username);
                
                logger.info("Token and all refresh tokens revoked successfully for user: {}", username);
                
                result.put("status", "SUCCESS");
                result.put("message", "User logged out successfully. Token and all refresh tokens have been revoked.");
                result.put("httpStatus", 200);
            } else {
                logger.warn("Logout failed - No valid Authorization header");
                result.put("status", "ERROR");
                result.put("message", "No valid token found in request");
                result.put("httpStatus", 400);
            }
        } catch (Exception e) {
            logger.error("Error during logout", e);
            result.put("status", "ERROR");
            result.put("message", "Error during logout: " + e.getMessage());
            result.put("httpStatus", 500);
        }
        
        return result;
    }
}

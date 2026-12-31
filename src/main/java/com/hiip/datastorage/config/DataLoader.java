package com.hiip.datastorage.config;

import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.hiip.datastorage.entity.User;
import com.hiip.datastorage.repository.UserRepository;
import com.hiip.datastorage.security.PasswordValidator;

@Component
public class DataLoader implements CommandLineRunner {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordValidator passwordValidator;
    private final String username;
    private final String password;
    private final String email;
    private final boolean resetOnStartup;

    public DataLoader(UserRepository userRepository, PasswordEncoder passwordEncoder, PasswordValidator passwordValidator,
            @Value("${hiip.admin.username:}") String username,
            @Value("${hiip.admin.password:}") String password,
            @Value("${hiip.admin.email:}") String email,
            @Value("${hiip.admin.reset-on-startup:false}") boolean resetOnStartup) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordValidator = passwordValidator;
        this.username = username;
        this.password = password;
        this.email = email;
        this.resetOnStartup = resetOnStartup;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (username.isBlank()) {
            if (resetOnStartup || !userRepository.existsByIsAdminTrue()) {
                throw new IllegalStateException("Set HIIP_ADMIN_USERNAME for initial administrator provisioning or reset");
            }
            rejectPublishedAdminPasswords();
            return;
        }

        User existing = userRepository.findByUsername(username).orElse(null);
        if (existing != null && !Boolean.TRUE.equals(existing.getIsAdmin())) {
            throw new IllegalStateException("Configured administrator username belongs to a non-admin user");
        }
        if (existing != null && !resetOnStartup) {
            rejectPublishedAdminPasswords();
            return;
        }
        int passwordBytes = password.getBytes(StandardCharsets.UTF_8).length;
        if (password.isBlank() || password.length() < 16 || passwordBytes > 72 || password.equalsIgnoreCase(username)
                || !passwordValidator.isPasswordValid(password)) {
            throw new IllegalStateException("Administrator password must meet the password policy, be at least 16 characters and at most 72 UTF-8 bytes, and differ from the username");
        }
        if (existing == null) {
            if (email.isBlank()) {
                throw new IllegalStateException("Set HIIP_ADMIN_EMAIL for initial administrator provisioning");
            }
            userRepository.save(new User(username, passwordEncoder.encode(password), email, true));
        } else {
            existing.setPassword(passwordEncoder.encode(password));
            if (!email.isBlank()) {
                existing.setEmail(email);
            }
            userRepository.save(existing);
        }
        rejectPublishedAdminPasswords();
    }

    private void rejectPublishedAdminPasswords() {
        for (User admin : userRepository.findByIsAdminTrue()) {
            if (passwordEncoder.matches("hiipa", admin.getPassword())
                    || passwordEncoder.matches("changeme123", admin.getPassword())) {
                throw new IllegalStateException("An administrator uses a previously published default password; reset it before starting");
            }
        }
    }
}
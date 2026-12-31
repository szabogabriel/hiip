package com.hiip.datastorage.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.hiip.datastorage.entity.User;
import com.hiip.datastorage.repository.UserRepository;
import com.hiip.datastorage.security.PasswordValidator;

class DataLoaderTest {
    private UserRepository users;
    private PasswordEncoder passwords;

    @BeforeEach
    void setup() {
        users = mock(UserRepository.class);
        passwords = new BCryptPasswordEncoder();
    }

    private DataLoader loader(String username, String password, String email, boolean reset) {
        return new DataLoader(users, passwords, new PasswordValidator(), username, password, email, reset);
    }

    @Test
    void missingProvisioningCredentialsFailIfNoAdministratorExists() {
        assertThatThrownBy(() -> loader("", "", "", false).run()).isInstanceOf(IllegalStateException.class);
        when(users.findByUsername("admin")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> loader("admin", "short", "a@example.invalid", false).run())
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> loader("admin", "T3st!Admin-Secret-77", "", false).run())
                .isInstanceOf(IllegalStateException.class);
        verify(users, never()).save(any());
    }

    @Test
    void provisionsExplicitAdministratorWithEncodedPassword() {
        when(users.findByUsername("admin")).thenReturn(Optional.empty());
        loader("admin", "T3st!Admin-Secret-77", "a@example.invalid", false).run();
        ArgumentCaptor<User> user = ArgumentCaptor.forClass(User.class);
        verify(users).save(user.capture());
        assertThat(user.getValue().getIsAdmin()).isTrue();
        assertThat(passwords.matches("T3st!Admin-Secret-77", user.getValue().getPassword())).isTrue();
    }

    @Test
    void existingAdminIsNotResetByDefaultOrWhenCredentialsAreOmitted() {
        User admin = new User("admin", "original-hash", "a@example.invalid", true);
        when(users.findByUsername("admin")).thenReturn(Optional.of(admin));
        loader("admin", "", "", false).run();
        when(users.existsByIsAdminTrue()).thenReturn(true);
        loader("", "", "", false).run();
        assertThat(admin.getPassword()).isEqualTo("original-hash");
        verify(users, never()).save(any());
        verify(users, never()).delete(any());
    }

    @Test
    void explicitResetUpdatesSameAdministratorAndPreservesIdentity() {
        User admin = new User("admin", "original-hash", "a@example.invalid", true);
        admin.setId(42L);
        when(users.findByUsername("admin")).thenReturn(Optional.of(admin));
        loader("admin", "T3st!Admin-Secret-77", "", true).run();
        assertThat(admin.getId()).isEqualTo(42L);
        assertThat(admin.getEmail()).isEqualTo("a@example.invalid");
        assertThat(passwords.matches("T3st!Admin-Secret-77", admin.getPassword())).isTrue();
        verify(users).save(admin);
        verify(users, never()).delete(any());
    }

    @Test
    void existingNonAdminIsNeverPromoted() {
        when(users.findByUsername("admin")).thenReturn(Optional.of(new User("admin", "hash", "a@example.invalid")));
        assertThatThrownBy(() -> loader("admin", "this-is-a-long-test-password", "a@example.invalid", true).run())
                .isInstanceOf(IllegalStateException.class);
        verify(users, never()).save(any());
    }

    @Test
    void refusesPreviouslyPublishedAdministratorPasswords() {
        User admin = new User("admin", passwords.encode("hiipa"), "a@example.invalid", true);
        when(users.existsByIsAdminTrue()).thenReturn(true);
        when(users.findByIsAdminTrue()).thenReturn(List.of(admin));
        assertThatThrownBy(() -> loader("", "", "", false).run())
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("published default password");
    }
}

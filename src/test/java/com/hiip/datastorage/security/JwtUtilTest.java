package com.hiip.datastorage.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class JwtUtilTest {
    @Test
    void rejectsBlankOrShortSecretBeforeServingRequests() {
        JwtUtil jwt = new JwtUtil();
        ReflectionTestUtils.setField(jwt, "secret", " ");
        assertThatThrownBy(jwt::validateSigningSecret).isInstanceOf(IllegalStateException.class);
        ReflectionTestUtils.setField(jwt, "secret", "short");
        assertThatThrownBy(jwt::validateSigningSecret).isInstanceOf(IllegalStateException.class);
        ReflectionTestUtils.setField(jwt, "secret", "c+rN1caROfq4wy6BOgC+767E857k8jA4ki5a19BGjf3cxR+XWLRDX7D5CFDHcjbRiPD5w+F5Dok6cZqS6IFGjg==");
        assertThatThrownBy(jwt::validateSigningSecret).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("former published");
    }

    @Test
    void acceptsSufficientTestSecret() {
        JwtUtil jwt = new JwtUtil();
        ReflectionTestUtils.setField(jwt, "secret", "test-only-signing-key-0123456789-abcdefghijklmnopqrstuvwxyz-0123456789");
        assertThatCode(jwt::validateSigningSecret).doesNotThrowAnyException();
    }
}

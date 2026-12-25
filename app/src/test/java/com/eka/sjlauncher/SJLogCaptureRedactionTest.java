package com.eka.sjlauncher;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SJLogCaptureRedactionTest {

    @Test
    public void redactsJsonAccessAndRefreshTokens() {
        String result = SJLogCapture.redactSecrets(
                "{\"access_token\":\"access-value-123\","
                        + "\"refresh_token\":\"refresh-value-456\"}"
        );
        assertTrue(result.contains("\"access_token\":\"[REDACTED]\""));
        assertTrue(result.contains("\"refresh_token\":\"[REDACTED]\""));
        assertFalse(result.contains("access-value-123"));
        assertFalse(result.contains("refresh-value-456"));
    }

    @Test
    public void redactsBearerAuthorizationHeader() {
        String result = SJLogCapture.redactSecrets(
                "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.secret.signature"
        );
        assertTrue(result.contains("Bearer [REDACTED]"));
        assertFalse(result.contains("eyJhbGciOiJIUzI1NiJ9"));
    }

    @Test
    public void redactsSecretsInUrlQueryParameters() {
        String result = SJLogCapture.redactSecrets(
                "https://example.invalid/callback?code=public-code"
                        + "&access_token=query-access-123"
                        + "&refresh_token=query-refresh-456"
                        + "&client_secret=query-secret-789"
        );
        assertTrue(result.contains("code=[REDACTED]"));
        assertTrue(result.contains("access_token=[REDACTED]"));
        assertTrue(result.contains("refresh_token=[REDACTED]"));
        assertTrue(result.contains("client_secret=[REDACTED]"));
        assertFalse(result.contains("public-code"));
        assertFalse(result.contains("query-access-123"));
        assertFalse(result.contains("query-refresh-456"));
        assertFalse(result.contains("query-secret-789"));
    }

    @Test
    public void redactsPasswordAndApiKeyAssignments() {
        String result = SJLogCapture.redactSecrets(
                "password=hunter2 api_key=key-value-123"
        );
        assertFalse(result.contains("hunter2"));
        assertFalse(result.contains("key-value-123"));
    }

    @Test
    public void preservesNullAndEmptyInput() {
        assertNull(SJLogCapture.redactSecrets(null));
        assertTrue(SJLogCapture.redactSecrets("").isEmpty());
    }
}

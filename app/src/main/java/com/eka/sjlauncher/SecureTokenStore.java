package com.eka.sjlauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class SecureTokenStore {

    private static final String STORE = "SJSecureTokens";
    private static final String ALIAS = "SJLauncher_MinecraftToken_Key";

    private static SecretKey getSecretKey() throws Exception {

        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);

        if (keyStore.containsAlias(ALIAS)) {
            return (SecretKey) keyStore.getKey(ALIAS, null);
        }

        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                "AndroidKeyStore"
        );

        generator.init(
                new KeyGenParameterSpec.Builder(
                        ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT
                                | KeyProperties.PURPOSE_DECRYPT
                )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(
                        KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        );

        return generator.generateKey();
    }

    public static void save(
            Context context,
            String accountId,
            String token) throws Exception {

        if (accountId == null || accountId.isEmpty()
                || token == null || token.isEmpty()) {
            throw new IllegalArgumentException(
                    "Account ID or token is empty");
        }

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getSecretKey());

        byte[] encrypted = cipher.doFinal(
                token.getBytes(StandardCharsets.UTF_8));

        String iv = Base64.encodeToString(
                cipher.getIV(), Base64.NO_WRAP);

        String data = Base64.encodeToString(
                encrypted, Base64.NO_WRAP);

        SharedPreferences prefs =
                context.getSharedPreferences(STORE, Context.MODE_PRIVATE);

        boolean saved = prefs.edit()
                .putString("token_" + accountId, iv + ":" + data)
                .commit();

        if (!saved) {
            throw new Exception("Unable to save encrypted token");
        }
    }

    public static String get(
            Context context,
            String accountId) throws Exception {

        SharedPreferences prefs =
                context.getSharedPreferences(STORE, Context.MODE_PRIVATE);

        String stored = prefs.getString(
                "token_" + accountId, null);

        if (stored == null) {
            return null;
        }

        String[] parts = stored.split(":", 2);

        if (parts.length != 2) {
            throw new Exception("Invalid encrypted token data");
        }

        byte[] iv = Base64.decode(parts[0], Base64.NO_WRAP);
        byte[] encrypted = Base64.decode(parts[1], Base64.NO_WRAP);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");

        cipher.init(
                Cipher.DECRYPT_MODE,
                getSecretKey(),
                new GCMParameterSpec(128, iv)
        );

        byte[] decrypted = cipher.doFinal(encrypted);

        return new String(decrypted, StandardCharsets.UTF_8);
    }

    public static void delete(
            Context context,
            String accountId) {

        context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
                .edit()
                .remove("token_" + accountId)
                .apply();
    }

    private SecureTokenStore() {
    }
}

package com.aike.crm.gmail;

import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class GmailTokenCipher {

    private static final int GCM_IV_LENGTH = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final GmailProperties properties;
    private volatile SecretKey key;

    public GmailTokenCipher(GmailProperties properties) {
        this.properties = properties;
    }

    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isBlank()) return null;
        try {
            byte[] iv = new byte[GCM_IV_LENGTH];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to encrypt Gmail token", exception);
        }
    }

    public String decrypt(String encoded) {
        if (encoded == null || encoded.isBlank()) return null;
        try {
            byte[] combined = Base64.getDecoder().decode(encoded);
            byte[] iv = new byte[GCM_IV_LENGTH];
            byte[] encrypted = new byte[combined.length - GCM_IV_LENGTH];
            System.arraycopy(combined, 0, iv, 0, iv.length);
            System.arraycopy(combined, iv.length, encrypted, 0, encrypted.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to decrypt Gmail token", exception);
        }
    }

    private SecretKey key() {
        SecretKey current = key;
        if (current != null) return current;
        synchronized (this) {
            if (key != null) return key;
            String configured = properties.getTokenKey();
            if (configured == null || configured.isBlank()) {
                if (!properties.isMock()) {
                    throw new IllegalStateException("GMAIL_TOKEN_KEY is required for real Gmail mode");
                }
                try {
                    KeyGenerator generator = KeyGenerator.getInstance("AES");
                    generator.init(256);
                    key = generator.generateKey();
                } catch (Exception exception) {
                    throw new IllegalStateException("Unable to create mock token key", exception);
                }
            } else {
                byte[] raw;
                try {
                    raw = Base64.getDecoder().decode(configured);
                } catch (IllegalArgumentException exception) {
                    throw new IllegalStateException("GMAIL_TOKEN_KEY must be Base64", exception);
                }
                if (raw.length != 32) {
                    throw new IllegalStateException("GMAIL_TOKEN_KEY must decode to 32 bytes");
                }
                key = new SecretKeySpec(raw, "AES");
            }
            return key;
        }
    }
}

package com.aike.crm.gmail.service;

import com.aike.crm.common.BusinessException;
import com.aike.crm.gmail.GmailAccount;
import com.aike.crm.gmail.GmailOAuthState;
import com.aike.crm.gmail.GmailProperties;
import com.aike.crm.gmail.GmailTokenCipher;
import com.aike.crm.gmail.client.GmailClient;
import com.aike.crm.gmail.client.GmailProfile;
import com.aike.crm.gmail.dto.GmailOAuthStart;
import com.aike.crm.gmail.dto.GmailStatus;
import com.aike.crm.gmail.mapper.GmailAccountMapper;
import com.aike.crm.gmail.mapper.GmailOAuthStateMapper;
import com.aike.crm.security.AuthUser;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class GmailOAuthService {

    private static final Logger log = LoggerFactory.getLogger(GmailOAuthService.class);
    public static final String GMAIL_METADATA_SCOPE = "https://www.googleapis.com/auth/gmail.metadata";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final GmailProperties properties;
    private final GmailClient gmailClient;
    private final GmailTokenCipher cipher;
    private final GmailAccountMapper accountMapper;
    private final GmailOAuthStateMapper stateMapper;
    private final ObjectMapper json;

    private final RestClient oauth = RestClient.builder().baseUrl("https://oauth2.googleapis.com").build();

    public GmailOAuthStart start(AuthUser actor) {
        if (!properties.realConfigured()) {
            throw new BusinessException(400, "Gmail OAuth 未配置：需要 client id、client secret、token key，且 gmail.mock=false");
        }
        String state = randomUrlSafe(32);
        String verifier = randomUrlSafe(48);
        GmailOAuthState stored = new GmailOAuthState();
        stored.setStateHash(sha256(state));
        stored.setEncryptedCodeVerifier(cipher.encrypt(verifier));
        stored.setRedirectUri(properties.getRedirectUri());
        stored.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        stateMapper.insert(stored);

        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(
                sha256Bytes(verifier));
        String url = UriComponentsBuilder.fromUriString("https://accounts.google.com/o/oauth2/v2/auth")
                .queryParam("client_id", properties.getClientId())
                .queryParam("redirect_uri", properties.getRedirectUri())
                .queryParam("response_type", "code")
                .queryParam("scope", GMAIL_METADATA_SCOPE)
                .queryParam("access_type", "offline")
                .queryParam("prompt", "consent")
                .queryParam("include_granted_scopes", "true")
                .queryParam("state", state)
                .queryParam("code_challenge", challenge)
                .queryParam("code_challenge_method", "S256")
                .build().toUriString();
        return new GmailOAuthStart(url);
    }

    public GmailStatus mockConnect(AuthUser actor) {
        if (!properties.isMock()) {
            throw new BusinessException(400, "当前不是 Mock 模式，不能使用合成 Gmail 连接");
        }
        GmailAccount account = currentAccount();
        if (account == null) {
            account = new GmailAccount();
            account.setEmail(properties.getMockAccountEmail());
            account.setCreatedAt(LocalDateTime.now());
        }
        account.setEncryptedAccessToken(cipher.encrypt("mock-access-token"));
        account.setEncryptedRefreshToken(cipher.encrypt("mock-refresh-token"));
        account.setAccessExpiresAt(LocalDateTime.now().plusHours(1));
        account.setScope(GMAIL_METADATA_SCOPE);
        account.setLabelName(properties.getLabelName());
        account.setLabelId(gmailClient.labelId("mock-access-token", properties.getLabelName()));
        account.setLabelInitialized(false);
        account.setStatus(account.getLabelId() == null ? "NEEDS_LABEL" : "CONNECTED");
        account.setLastError(account.getLabelId() == null ? "标签 " + properties.getLabelName() + " 不存在" : null);
        account.setConnectedBy(actor == null ? "system" : actor.username());
        if (account.getId() == null) accountMapper.insert(account);
        else accountMapper.updateById(account);
        clearHistory(account);
        return status();
    }

    public GmailStatus status() {
        GmailAccount account = currentAccount();
        if (account == null) {
            return new GmailStatus(false, properties.isMock(), properties.realConfigured(),
                    null, null, properties.getLabelName(), null, null, null, "DISCONNECTED", null);
        }
        boolean connected = !"DISCONNECTED".equals(account.getStatus());
        return new GmailStatus(connected, properties.isMock(), properties.realConfigured(),
                account.getEmail(), account.getScope(), account.getLabelName(), account.getLabelId(),
                account.getHistoryId(), account.getLastSyncAt(), account.getStatus(), account.getLastError());
    }

    public String callback(String code, String state, String error) {
        GmailOAuthState stored = stateMapper.selectOne(new LambdaQueryWrapper<GmailOAuthState>()
                .eq(GmailOAuthState::getStateHash, sha256(state == null ? "" : state))
                .last("LIMIT 1"));
        if (stored == null || stored.getConsumedAt() != null || stored.getExpiresAt().isBefore(LocalDateTime.now())) {
            return redirect("oauth_state_invalid");
        }
        stored.setConsumedAt(LocalDateTime.now());
        stateMapper.updateById(stored);
        if (error != null && !error.isBlank()) {
            return redirect("oauth_cancelled");
        }
        if (code == null || code.isBlank()) {
            return redirect("oauth_code_missing");
        }
        String stage = "exchange";
        try {
            String verifier = cipher.decrypt(stored.getEncryptedCodeVerifier());
            JsonNode token = exchangeCode(code, verifier);
            String access = token.path("access_token").asText(null);
            String refresh = token.path("refresh_token").asText(null);
            String scope = token.path("scope").asText("");
            if (access == null || !scope.contains(GMAIL_METADATA_SCOPE)) {
                return redirect("oauth_scope_missing");
            }
            stage = "profile";
            GmailProfile profile = gmailClient.profile(access);
            if (properties.getAllowedAccount() != null && !properties.getAllowedAccount().isBlank()
                    && !properties.getAllowedAccount().equalsIgnoreCase(profile.emailAddress())) {
                return redirect("oauth_account_not_allowed");
            }
            stage = "labels";
            String labelId = gmailClient.labelId(access, properties.getLabelName());
            stage = "persist";
            GmailAccount account = accountMapper.selectOne(new LambdaQueryWrapper<GmailAccount>()
                    .eq(GmailAccount::getEmail, profile.emailAddress()).last("LIMIT 1"));
            if (account == null) {
                account = new GmailAccount();
                account.setEmail(profile.emailAddress());
                account.setCreatedAt(LocalDateTime.now());
            }
            account.setEncryptedAccessToken(cipher.encrypt(access));
            if (refresh != null && !refresh.isBlank()) {
                account.setEncryptedRefreshToken(cipher.encrypt(refresh));
            }
            long expiresIn = token.path("expires_in").asLong(3600);
            account.setAccessExpiresAt(LocalDateTime.now().plusSeconds(expiresIn));
            account.setScope(scope);
            account.setLabelName(properties.getLabelName());
            account.setLabelId(labelId);
            account.setLabelInitialized(false);
            account.setStatus(labelId == null ? "NEEDS_LABEL" : "CONNECTED");
            account.setLastError(labelId == null ? "标签 " + properties.getLabelName() + " 不存在" : null);
            account.setConnectedBy("oauth");
            if (account.getId() == null) accountMapper.insert(account);
            else accountMapper.updateById(account);
            clearHistory(account);
            return redirect(null);
        } catch (RestClientResponseException exception) {
            log.warn("Gmail OAuth failed: stage={}, status={}, error={}",
                    stage, exception.getStatusCode().value(), safeOAuthError(exception));
            return redirect("oauth_exchange_failed");
        } catch (Exception exception) {
            log.warn("Gmail OAuth failed: stage={}, class={}, cause={}", stage,
                    exception.getClass().getSimpleName(),
                    exception.getCause() == null ? "none" : exception.getCause().getClass().getSimpleName());
            return redirect("oauth_exchange_failed");
        }
    }

    public String accessToken(GmailAccount account) {
        if (properties.isMock()) {
            return "mock-access-token";
        }
        String access = cipher.decrypt(account.getEncryptedAccessToken());
        if (access != null && account.getAccessExpiresAt() != null
                && account.getAccessExpiresAt().isAfter(LocalDateTime.now().plusSeconds(60))) {
            return access;
        }
        String refresh = cipher.decrypt(account.getEncryptedRefreshToken());
        if (refresh == null || refresh.isBlank()) {
            markReauth(account, "缺少 refresh token，请重新授权");
            throw new BusinessException(401, "Gmail 授权已失效，请重新连接");
        }
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("client_id", properties.getClientId());
            form.add("client_secret", properties.getClientSecret());
            form.add("grant_type", "refresh_token");
            form.add("refresh_token", refresh);
            String body = oauth.post().uri("/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form).retrieve().body(String.class);
            JsonNode token = json.readTree(body);
            String next = token.path("access_token").asText(null);
            if (next == null) throw new IllegalStateException("missing access token");
            account.setEncryptedAccessToken(cipher.encrypt(next));
            account.setAccessExpiresAt(LocalDateTime.now().plusSeconds(token.path("expires_in").asLong(3600)));
            account.setStatus("CONNECTED");
            account.setLastError(null);
            accountMapper.updateById(account);
            return next;
        } catch (Exception exception) {
            markReauth(account, "Gmail refresh token 已失效或网络异常");
            throw new BusinessException(401, "Gmail 授权已失效，请重新连接");
        }
    }

    public GmailStatus disconnect(AuthUser actor) {
        GmailAccount account = currentAccount();
        if (account == null) return status();
        if (!properties.isMock()) {
            try {
                String token = cipher.decrypt(account.getEncryptedRefreshToken());
                if (token == null) token = cipher.decrypt(account.getEncryptedAccessToken());
                if (token != null) gmailClient.revoke(token);
            } catch (Exception ignored) {
                // Local disconnect must still complete if Google is unavailable.
            }
        }
        accountMapper.update(null, new LambdaUpdateWrapper<GmailAccount>()
                .eq(GmailAccount::getId, account.getId())
                .set(GmailAccount::getEncryptedAccessToken, null)
                .set(GmailAccount::getEncryptedRefreshToken, null)
                .set(GmailAccount::getAccessExpiresAt, null)
                .set(GmailAccount::getHistoryId, null)
                .set(GmailAccount::getStatus, "DISCONNECTED")
                .set(GmailAccount::getLastError, null));
        account.setEncryptedAccessToken(null);
        account.setEncryptedRefreshToken(null);
        account.setAccessExpiresAt(null);
        account.setHistoryId(null);
        account.setStatus("DISCONNECTED");
        account.setLastError(null);
        return status();
    }

    private void clearHistory(GmailAccount account) {
        if (account.getId() != null) {
            accountMapper.update(null, new LambdaUpdateWrapper<GmailAccount>()
                    .eq(GmailAccount::getId, account.getId())
                    .set(GmailAccount::getHistoryId, null));
        }
        account.setHistoryId(null);
    }

    public GmailAccount currentAccount() {
        return accountMapper.selectOne(new LambdaQueryWrapper<GmailAccount>()
                .orderByDesc(GmailAccount::getId).last("LIMIT 1"));
    }

    public void markReauth(GmailAccount account, String message) {
        account.setStatus("REAUTH_REQUIRED");
        account.setLastError(message);
        accountMapper.updateById(account);
    }

    private JsonNode exchangeCode(String code, String verifier) throws Exception {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("client_id", properties.getClientId());
        form.add("client_secret", properties.getClientSecret());
        form.add("redirect_uri", properties.getRedirectUri());
        form.add("code_verifier", verifier);
        String body = oauth.post().uri("/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form).retrieve().body(String.class);
        return json.readTree(body);
    }

    private String redirect(String error) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(properties.getFrontendUrl());
        if (error == null) builder.queryParam("connected", "1");
        else builder.queryParam("gmail_error", error);
        return builder.encode().build().toUriString();
    }

    private String safeOAuthError(RestClientResponseException exception) {
        try {
            String code = json.readTree(exception.getResponseBodyAsString()).path("error").asText("unknown");
            return java.util.Set.of("invalid_grant", "invalid_client", "invalid_request", "unauthorized_client",
                    "redirect_uri_mismatch", "access_denied", "server_error", "temporarily_unavailable")
                    .contains(code) ? code : "unknown";
        } catch (Exception ignored) {
            return "unknown";
        }
    }

    private String randomUrlSafe(int bytes) {
        byte[] value = new byte[bytes];
        RANDOM.nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private String sha256(String value) {
        return HexFormat.of().formatHex(sha256Bytes(value));
    }

    private byte[] sha256Bytes(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}

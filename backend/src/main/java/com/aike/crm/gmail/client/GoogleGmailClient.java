package com.aike.crm.gmail.client;

import com.aike.crm.gmail.GmailProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(prefix = "gmail", name = "mock", havingValue = "false")
public class GoogleGmailClient implements GmailClient {

    private static final String GMAIL_BASE = "https://gmail.googleapis.com";
    private static final List<String> METADATA_HEADERS = List.of(
            "From", "To", "Cc", "Subject", "Message-ID", "In-Reply-To", "References",
            "Date", "X-Failed-Recipients", "Auto-Submitted", "Precedence", "List-Id");

    private final GmailProperties properties;
    private final ObjectMapper json;
    private final RestClient gmail;
    private final RestClient oauth;

    public GoogleGmailClient(GmailProperties properties, ObjectMapper json) {
        this.properties = properties;
        this.json = json;
        this.gmail = RestClient.builder().baseUrl(GMAIL_BASE).build();
        this.oauth = RestClient.builder().baseUrl("https://oauth2.googleapis.com").build();
    }

    @Override
    public GmailProfile profile(String accessToken) {
        try {
            String body = gmail.get()
                    .uri("/gmail/v1/users/me/profile")
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .body(String.class);
            JsonNode node = json.readTree(body);
            return new GmailProfile(node.path("emailAddress").asText(), node.path("historyId").asText(null));
        } catch (RestClientResponseException exception) {
            throw map(exception, false);
        } catch (Exception exception) {
            throw new GmailApiException(500, "profile_failed", "Gmail profile request failed", true, false);
        }
    }

    @Override
    public String labelId(String accessToken, String labelName) {
        try {
            String body = gmail.get()
                    .uri("/gmail/v1/users/me/labels")
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .body(String.class);
            for (JsonNode label : json.readTree(body).path("labels")) {
                if (labelName.equals(label.path("name").asText())) {
                    return label.path("id").asText();
                }
            }
            return null;
        } catch (RestClientResponseException exception) {
            throw map(exception, false);
        } catch (Exception exception) {
            throw new GmailApiException(500, "labels_failed", "Gmail labels request failed", true, false);
        }
    }

    @Override
    public java.util.List<String> labelNames(String accessToken) {
        try {
            String body = gmail.get()
                    .uri("/gmail/v1/users/me/labels")
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .body(String.class);
            java.util.List<String> names = new ArrayList<>();
            for (JsonNode label : json.readTree(body).path("labels")) {
                names.add(label.path("name").asText());
            }
            return names;
        } catch (RestClientResponseException exception) {
            throw map(exception, false);
        } catch (Exception exception) {
            throw new GmailApiException(500, "labels_failed", "Gmail labels request failed", true, false);
        }
    }

    @Override
    public GmailBatch fetch(String accessToken, String labelId, String historyId, int maxResults) {
        if (historyId != null && !historyId.isBlank()) {
            return fetchHistory(accessToken, labelId, historyId, maxResults);
        }
        return fetchLabel(accessToken, labelId, maxResults);
    }

    private GmailBatch fetchHistory(String accessToken, String labelId, String historyId, int maxResults) {
        try {
            String uri = UriComponentsBuilder.fromPath("/gmail/v1/users/me/history")
                    .queryParam("startHistoryId", historyId)
                    .queryParam("historyTypes", "messageAdded").queryParam("historyTypes", "labelAdded")
                    .queryParam("labelId", labelId)
                    .queryParam("maxResults", maxResults)
                    .build().toUriString();
            String body = gmail.get().uri(uri)
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve().body(String.class);
            JsonNode root = json.readTree(body);
            Map<String, JsonNode> ids = new LinkedHashMap<>();
            for (JsonNode history : root.path("history")) {
                for (JsonNode added : history.path("messagesAdded")) {
                    JsonNode message = added.path("message");
                    ids.putIfAbsent(message.path("id").asText(), message);
                }
                for (JsonNode added : history.path("labelsAdded")) {
                    JsonNode message = added.path("message");
                    ids.putIfAbsent(message.path("id").asText(), message);
                }
            }
            List<GmailMessage> messages = new ArrayList<>();
            for (String id : ids.keySet()) {
                GmailMessage message = fetchMetadata(accessToken, id);
                if (message.labelIds().contains(labelId)) {
                    messages.add(message);
                }
            }
            String next = root.path("historyId").asText(historyId);
            return new GmailBatch(messages, next, false);
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 404) {
                throw new GmailApiException(404, "history_expired", "Gmail history cursor expired", false, true);
            }
            throw map(exception, false);
        } catch (GmailApiException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new GmailApiException(500, "history_failed", "Gmail history request failed", true, false);
        }
    }

    private GmailBatch fetchLabel(String accessToken, String labelId, int maxResults) {
        try {
            UriComponentsBuilder builder = UriComponentsBuilder.fromPath("/gmail/v1/users/me/messages")
                    .queryParam("labelIds", labelId)
                    .queryParam("maxResults", maxResults);
            String body = gmail.get().uri(builder.build().toUriString())
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve().body(String.class);
            JsonNode root = json.readTree(body);
            List<GmailMessage> messages = new ArrayList<>();
            for (JsonNode message : root.path("messages")) {
                messages.add(fetchMetadata(accessToken, message.path("id").asText()));
            }
            GmailProfile profile = profile(accessToken);
            return new GmailBatch(messages, profile.historyId(), false);
        } catch (RestClientResponseException exception) {
            throw map(exception, false);
        } catch (GmailApiException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new GmailApiException(500, "messages_failed", "Gmail message list failed", true, false);
        }
    }

    private GmailMessage fetchMetadata(String accessToken, String messageId) {
        try {
            UriComponentsBuilder builder = UriComponentsBuilder
                    .fromPath("/gmail/v1/users/me/messages/{id}")
                    .queryParam("format", "metadata");
            METADATA_HEADERS.forEach(header -> builder.queryParam("metadataHeaders", header));
            String body = gmail.get().uri(builder.buildAndExpand(messageId).toUriString())
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve().body(String.class);
            JsonNode root = json.readTree(body);
            Map<String, String> headers = new LinkedHashMap<>();
            for (JsonNode header : root.path("payload").path("headers")) {
                headers.put(header.path("name").asText(), header.path("value").asText());
            }
            List<String> labels = new ArrayList<>();
            root.path("labelIds").forEach(node -> labels.add(node.asText()));
            long internalDate = root.path("internalDate").asLong(Instant.now().toEpochMilli());
            return new GmailMessage(
                    root.path("id").asText(messageId),
                    root.path("threadId").asText(null),
                    root.path("historyId").asText(null),
                    headers.getOrDefault("From", ""),
                    headers.getOrDefault("To", ""),
                    headers,
                    internalDate,
                    labels);
        } catch (RestClientResponseException exception) {
            throw map(exception, false);
        } catch (GmailApiException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new GmailApiException(500, "message_failed", "Gmail message metadata failed", true, false);
        }
    }

    @Override
    public GmailMessage fetchMessage(String accessToken, String messageId) {
        return fetchMetadata(accessToken, messageId);
    }

    @Override
    public void revoke(String token) {
        try {
            oauth.post().uri("/revoke?token={token}", token).retrieve().toBodilessEntity();
        } catch (Exception ignored) {
            // Disconnect still removes local tokens if Google is unavailable.
        }
    }

    private GmailApiException map(RestClientResponseException exception, boolean history) {
        int status = exception.getStatusCode().value();
        boolean retryable = status == 429 || status >= 500;
        return new GmailApiException(status, status == 401 ? "invalid_grant" : "gmail_http_" + status,
                "Gmail API request failed (" + status + ")", retryable,
                history && status == 404);
    }
}


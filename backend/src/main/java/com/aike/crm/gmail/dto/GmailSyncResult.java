package com.aike.crm.gmail.dto;

public record GmailSyncResult(int fetched, int inserted, int needsReview, String status, String message) {
}

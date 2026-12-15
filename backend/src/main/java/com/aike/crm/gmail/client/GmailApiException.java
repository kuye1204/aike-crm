package com.aike.crm.gmail.client;

public class GmailApiException extends RuntimeException {

    private final int status;
    private final String errorCode;
    private final boolean retryable;
    private final boolean historyExpired;

    public GmailApiException(int status, String errorCode, String message, boolean retryable, boolean historyExpired) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
        this.retryable = retryable;
        this.historyExpired = historyExpired;
    }

    public int status() { return status; }
    public String errorCode() { return errorCode; }
    public boolean retryable() { return retryable; }
    public boolean historyExpired() { return historyExpired; }
}

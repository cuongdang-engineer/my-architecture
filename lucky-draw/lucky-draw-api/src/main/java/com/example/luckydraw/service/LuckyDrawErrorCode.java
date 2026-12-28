package com.example.luckydraw.service;

import org.springframework.http.HttpStatus;

public enum LuckyDrawErrorCode {
    PLAYER_NOT_FOUND(HttpStatus.NOT_FOUND, "The player does not exist"),
    CAMPAIGN_NOT_STARTED(HttpStatus.CONFLICT, "The campaign has not started"),
    NO_SPINS_LEFT(HttpStatus.CONFLICT, "No spins left"),
    REQUEST_ID_CONFLICT(HttpStatus.CONFLICT, "The request ID was used by another player");

    private final HttpStatus status;
    private final String message;

    LuckyDrawErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() {
        return status;
    }

    public String message() {
        return message;
    }
}

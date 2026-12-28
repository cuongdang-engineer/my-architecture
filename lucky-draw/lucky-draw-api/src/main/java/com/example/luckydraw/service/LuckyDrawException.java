package com.example.luckydraw.service;

public class LuckyDrawException extends RuntimeException {

    private final LuckyDrawErrorCode errorCode;

    public LuckyDrawException(LuckyDrawErrorCode errorCode) {
        super(errorCode.message());
        this.errorCode = errorCode;
    }

    public LuckyDrawErrorCode errorCode() {
        return errorCode;
    }
}

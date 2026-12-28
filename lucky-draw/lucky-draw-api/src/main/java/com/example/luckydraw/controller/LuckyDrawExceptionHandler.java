package com.example.luckydraw.controller;

import com.example.luckydraw.service.LuckyDrawErrorCode;
import com.example.luckydraw.service.LuckyDrawException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class LuckyDrawExceptionHandler {

    private static final String CODE_PROPERTY = "code";

    @ExceptionHandler(LuckyDrawException.class)
    ProblemDetail handleLuckyDrawException(LuckyDrawException exception) {
        return buildProblem(exception.errorCode());
    }

    @ExceptionHandler(DuplicateKeyException.class)
    ProblemDetail handleDuplicateKey(DuplicateKeyException exception) {
        return buildProblem(LuckyDrawErrorCode.REQUEST_ID_CONFLICT);
    }

    private ProblemDetail buildProblem(LuckyDrawErrorCode errorCode) {
        var problem = ProblemDetail.forStatusAndDetail(errorCode.status(), errorCode.message());
        problem.setProperty(CODE_PROPERTY, errorCode.name());
        return problem;
    }
}

package com.example.luckydraw.dashboard.controller;

import com.example.luckydraw.dashboard.service.LabException;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class LabExceptionHandler {

    @ExceptionHandler(LabException.class)
    ProblemDetail handleLabException(LabException exception) {
        return ProblemDetail.forStatusAndDetail(exception.status(), exception.getMessage());
    }
}

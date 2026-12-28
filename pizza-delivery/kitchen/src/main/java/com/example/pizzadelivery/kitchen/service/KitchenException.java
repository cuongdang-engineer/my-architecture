package com.example.pizzadelivery.kitchen.service;

import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

public class KitchenException extends ErrorResponseException {

    private static final String CODE_PROPERTY = "code";

    KitchenException(KitchenErrorCode errorCode) {
        super(errorCode.status(), buildProblem(errorCode), null);
    }

    private static ProblemDetail buildProblem(KitchenErrorCode errorCode) {
        var problem = ProblemDetail.forStatusAndDetail(errorCode.status(), errorCode.message());
        problem.setProperty(CODE_PROPERTY, errorCode.name());
        return problem;
    }
}

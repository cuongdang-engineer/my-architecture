package com.example.pizzadelivery.delivery.service;

import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

public class DeliveryException extends ErrorResponseException {

    private static final String CODE_PROPERTY = "code";

    DeliveryException(DeliveryErrorCode errorCode) {
        super(errorCode.status(), buildProblem(errorCode), null);
    }

    private static ProblemDetail buildProblem(DeliveryErrorCode errorCode) {
        var problem = ProblemDetail.forStatusAndDetail(errorCode.status(), errorCode.message());
        problem.setProperty(CODE_PROPERTY, errorCode.name());
        return problem;
    }
}

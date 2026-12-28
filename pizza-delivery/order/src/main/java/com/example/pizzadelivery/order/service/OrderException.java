package com.example.pizzadelivery.order.service;

import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

public class OrderException extends ErrorResponseException {

    private static final String CODE_PROPERTY = "code";

    OrderException(OrderErrorCode errorCode) {
        super(errorCode.status(), buildProblem(errorCode), null);
    }

    private static ProblemDetail buildProblem(OrderErrorCode errorCode) {
        var problem = ProblemDetail.forStatusAndDetail(errorCode.status(), errorCode.message());
        problem.setProperty(CODE_PROPERTY, errorCode.name());
        return problem;
    }
}

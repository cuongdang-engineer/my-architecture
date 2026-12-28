package com.example.pizzadelivery.payment.service;

import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

public class PaymentException extends ErrorResponseException {

    private static final String CODE_PROPERTY = "code";

    PaymentException(PaymentErrorCode errorCode) {
        super(errorCode.status(), buildProblem(errorCode), null);
    }

    private static ProblemDetail buildProblem(PaymentErrorCode errorCode) {
        var problem = ProblemDetail.forStatusAndDetail(errorCode.status(), errorCode.message());
        problem.setProperty(CODE_PROPERTY, errorCode.name());
        return problem;
    }
}

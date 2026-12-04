package org.kajip.app.greeting.web;

import org.kajip.app.greeting.service.GreetingNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// The service layer knows nothing of HTTP, so its exceptions become responses here.
@RestControllerAdvice
class GreetingExceptionHandler {

  @ExceptionHandler(GreetingNotFoundException.class)
  ProblemDetail notFound(GreetingNotFoundException exception) {
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    problem.setTitle("Greeting not found");
    return problem;
  }
}

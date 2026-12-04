package org.kajip.app.greeting.web;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;

import org.kajip.app.greeting.service.GreetingNotFoundException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Turns the greeting feature's exceptions into RFC 9457 problem details.
 *
 * <p>Scoped to this feature's controller so another feature can answer differently. Other errors
 * fall through to Spring Boot's handler, enabled by spring.mvc.problemdetails.enabled. That handler
 * backs off if any advice extends ResponseEntityExceptionHandler, so do not extend it here. It also
 * runs at order 0, so this advice takes the highest precedence to answer validation errors itself.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = GreetingController.class)
class GreetingExceptionHandler {

  // The service layer knows nothing of HTTP, so its exceptions become responses here.
  @ExceptionHandler(GreetingNotFoundException.class)
  ProblemDetail notFound(GreetingNotFoundException exception) {
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    problem.setTitle("Greeting not found");
    return problem;
  }

  // Spring's default body says only "Invalid request content.", so name the failing fields.
  @ExceptionHandler(MethodArgumentNotValidException.class)
  ProblemDetail invalid(MethodArgumentNotValidException exception) {
    ProblemDetail problem = exception.getBody();
    problem.setProperty(
        "errors",
        exception.getBindingResult().getFieldErrors().stream()
            .collect(
                groupingBy(
                    FieldError::getField, mapping(FieldError::getDefaultMessage, toList()))));
    return problem;
  }
}

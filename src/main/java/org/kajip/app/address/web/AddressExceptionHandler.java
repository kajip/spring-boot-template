package org.kajip.app.address.web;

import org.kajip.app.address.service.AddressLookupFailedException;
import org.kajip.app.address.service.AddressLookupTimeoutException;
import org.kajip.app.address.service.AddressNotFoundException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Turns address lookup failures into problem details. Scoped to {@link AddressController} and run
 * before Spring Boot's handler, which still answers anything not handled here, such as a malformed
 * zipcode. The upstream failure's own message is logged by the client and kept out of the answer.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = AddressController.class)
class AddressExceptionHandler {

  @ExceptionHandler
  ProblemDetail notFound(AddressNotFoundException exception) {
    return problem(HttpStatus.NOT_FOUND, "Address not found", exception.getMessage());
  }

  @ExceptionHandler
  ProblemDetail failed(AddressLookupFailedException exception) {
    return problem(
        HttpStatus.BAD_GATEWAY, "Address lookup failed", "The postal code service failed.");
  }

  @ExceptionHandler
  ProblemDetail timedOut(AddressLookupTimeoutException exception) {
    return problem(
        HttpStatus.GATEWAY_TIMEOUT,
        "Address lookup timed out",
        "The postal code service did not answer in time.");
  }

  private static ProblemDetail problem(HttpStatus status, String title, String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setTitle(title);
    return problem;
  }
}

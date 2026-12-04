package org.kajip.app.greeting.web;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.kajip.app.greeting.domain.Greeting;
import org.kajip.app.greeting.service.GreetingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/greetings")
class GreetingController {

  // Error responses are declared for the OpenAPI document; the handlers answer them at run time.
  // An operation that declares any response also needs @ResponseStatus, or springdoc drops the
  // success response it would otherwise infer.
  private static final String PROBLEM = MediaType.APPLICATION_PROBLEM_JSON_VALUE;
  private static final String BAD_REQUEST = "400";
  private static final String NOT_FOUND_CODE = "404";
  private static final String INVALID = "Invalid id or request body";
  private static final String NOT_FOUND = "Greeting not found";
  private static final String BY_ID = "/{id}";

  private final GreetingService service;

  GreetingController(GreetingService service) {
    this.service = service;
  }

  @GetMapping
  List<Greeting> greetings() {
    return service.findAll();
  }

  @ApiResponse(
      responseCode = BAD_REQUEST,
      description = INVALID,
      content =
          @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = NOT_FOUND_CODE,
      description = NOT_FOUND,
      content =
          @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping(BY_ID)
  @ResponseStatus(HttpStatus.OK)
  Greeting greeting(@PathVariable long id) {
    return service.findById(id);
  }

  // ResponseEntity sets 201 at run time; the annotation lets springdoc document it as well.
  @ApiResponse(
      responseCode = BAD_REQUEST,
      description = INVALID,
      content =
          @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  ResponseEntity<Greeting> create(@Valid @RequestBody GreetingRequest request) {
    Greeting created = service.create(request.message());
    // Built from the request so the URI stays right behind a context path or a proxy prefix.
    return ResponseEntity.created(
            ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path(BY_ID)
                .buildAndExpand(created.id())
                .toUri())
        .body(created);
  }

  @ApiResponse(
      responseCode = BAD_REQUEST,
      description = INVALID,
      content =
          @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = NOT_FOUND_CODE,
      description = NOT_FOUND,
      content =
          @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping(BY_ID)
  @ResponseStatus(HttpStatus.OK)
  Greeting update(@PathVariable long id, @Valid @RequestBody GreetingRequest request) {
    return service.update(id, request.message());
  }

  @ApiResponse(
      responseCode = BAD_REQUEST,
      description = INVALID,
      content =
          @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = NOT_FOUND_CODE,
      description = NOT_FOUND,
      content =
          @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
  @DeleteMapping(BY_ID)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void delete(@PathVariable long id) {
    service.delete(id);
  }
}

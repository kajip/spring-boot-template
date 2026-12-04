package org.kajip.app.address.web;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.kajip.app.address.domain.Address;
import org.kajip.app.address.service.AddressService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/addresses")
class AddressController {

  // Error responses are declared for the OpenAPI document; the handlers answer them at run time.
  // An operation that declares any response also needs @ResponseStatus, or springdoc drops the
  // success response it would otherwise infer.
  private static final String PROBLEM = MediaType.APPLICATION_PROBLEM_JSON_VALUE;

  private final AddressService service;

  AddressController(AddressService service) {
    this.service = service;
  }

  // Validated here so a malformed zipcode answers 400 without calling zipcloud.
  @ApiResponse(
      responseCode = "400",
      description = "Zipcode is not 7 digits",
      content =
          @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "404",
      description = "No address for the zipcode",
      content =
          @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "502",
      description = "The postal code service failed",
      content =
          @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "504",
      description = "The postal code service did not answer in time",
      content =
          @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{zipcode}")
  @ResponseStatus(HttpStatus.OK)
  List<Address> addresses(@PathVariable @Pattern(regexp = "\\d{7}") String zipcode) {
    return service.findByZipcode(zipcode);
  }
}

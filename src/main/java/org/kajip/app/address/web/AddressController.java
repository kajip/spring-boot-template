package org.kajip.app.address.web;

import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.kajip.app.address.domain.Address;
import org.kajip.app.address.service.AddressService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/addresses")
class AddressController {

  private final AddressService service;

  AddressController(AddressService service) {
    this.service = service;
  }

  // Validated here so a malformed zipcode answers 400 without calling zipcloud.
  @GetMapping("/{zipcode}")
  List<Address> addresses(@PathVariable @Pattern(regexp = "\\d{7}") String zipcode) {
    return service.findByZipcode(zipcode);
  }
}

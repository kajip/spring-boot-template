package org.kajip.app.greeting.web;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.kajip.app.greeting.domain.Greeting;
import org.kajip.app.greeting.service.GreetingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class GreetingController {

  private final GreetingService service;

  GreetingController(GreetingService service) {
    this.service = service;
  }

  @GetMapping("/greetings")
  List<Greeting> greetings() {
    return service.findAll();
  }

  @GetMapping("/greetings/{id}")
  Greeting greeting(@PathVariable long id) {
    return service.findById(id);
  }

  @PostMapping("/greetings")
  ResponseEntity<Greeting> create(@Valid @RequestBody GreetingRequest request) {
    Greeting created = service.create(request.message());
    return ResponseEntity.created(URI.create("/greetings/" + created.id())).body(created);
  }
}

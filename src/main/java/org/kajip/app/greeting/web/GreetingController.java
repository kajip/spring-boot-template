package org.kajip.app.greeting.web;

import jakarta.validation.Valid;
import java.util.List;
import org.kajip.app.greeting.domain.Greeting;
import org.kajip.app.greeting.service.GreetingService;
import org.springframework.http.HttpStatus;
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

  private static final String BY_ID = "/{id}";

  private final GreetingService service;

  GreetingController(GreetingService service) {
    this.service = service;
  }

  @GetMapping
  List<Greeting> greetings() {
    return service.findAll();
  }

  @GetMapping(BY_ID)
  Greeting greeting(@PathVariable long id) {
    return service.findById(id);
  }

  // ResponseEntity sets 201 at run time; the annotation lets springdoc document it as well.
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

  @PutMapping(BY_ID)
  Greeting update(@PathVariable long id, @Valid @RequestBody GreetingRequest request) {
    return service.update(id, request.message());
  }

  @DeleteMapping(BY_ID)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void delete(@PathVariable long id) {
    service.delete(id);
  }
}

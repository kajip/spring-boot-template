package org.kajip.app.greeting.web;

import java.util.List;
import org.kajip.app.greeting.domain.Greeting;
import org.kajip.app.greeting.service.GreetingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
}

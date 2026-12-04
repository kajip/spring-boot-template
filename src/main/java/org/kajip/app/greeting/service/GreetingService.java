package org.kajip.app.greeting.service;

import java.util.List;
import org.kajip.app.greeting.domain.Greeting;
import org.kajip.app.greeting.persistence.GreetingRepository;
import org.springframework.stereotype.Service;

@Service
public class GreetingService {

  private final GreetingRepository repository;

  public GreetingService(GreetingRepository repository) {
    this.repository = repository;
  }

  public List<Greeting> findAll() {
    return repository.findAll();
  }

  public Greeting findById(long id) {
    return repository.findById(id).orElseThrow(() -> new GreetingNotFoundException(id));
  }

  public Greeting create(String message) {
    return repository.save(new Greeting(null, message));
  }
}

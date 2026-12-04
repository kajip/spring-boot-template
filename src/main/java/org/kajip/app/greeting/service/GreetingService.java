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

  public Greeting update(long id, String message) {
    requireExisting(id);
    return repository.save(new Greeting(id, message));
  }

  public void delete(long id) {
    requireExisting(id);
    repository.deleteById(id);
  }

  // Spring Data JDBC's save returns normally for a missing id instead of reporting it.
  private void requireExisting(long id) {
    if (!repository.existsById(id)) {
      throw new GreetingNotFoundException(id);
    }
  }
}

package org.kajip.app.greeting.service;

import java.util.List;
import org.kajip.app.greeting.domain.Greeting;
import org.kajip.app.greeting.persistence.GreetingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// The class owns the transaction boundary. Under READ COMMITTED, update and delete can still see a
// row that another transaction deletes after requireExisting; that race is accepted in this sample.
@Service
@Transactional
public class GreetingService {

  private final GreetingRepository repository;

  public GreetingService(GreetingRepository repository) {
    this.repository = repository;
  }

  @Transactional(readOnly = true)
  public List<Greeting> findAll() {
    return repository.findAll();
  }

  @Transactional(readOnly = true)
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

  // Checked up front so that a missing id answers 404 rather than whatever save would do.
  private void requireExisting(long id) {
    if (!repository.existsById(id)) {
      throw new GreetingNotFoundException(id);
    }
  }
}

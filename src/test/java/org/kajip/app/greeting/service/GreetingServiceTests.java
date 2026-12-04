package org.kajip.app.greeting.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.kajip.app.greeting.domain.Greeting;
import org.kajip.app.greeting.persistence.GreetingRepository;
import org.kajip.testing.UnitTest;

@UnitTest
class GreetingServiceTests {

  private final GreetingRepository repository = mock(GreetingRepository.class);
  private final GreetingService service = new GreetingService(repository);

  @Test
  void findAllReturnsWhatTheRepositoryFinds() {
    given(repository.findAll()).willReturn(List.of(new Greeting(1L, "Hi")));

    assertThat(service.findAll()).containsExactly(new Greeting(1L, "Hi"));
  }
}

package org.kajip.app.greeting.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.Optional;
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

  @Test
  void findByIdReturnsTheGreeting() {
    given(repository.findById(1L)).willReturn(Optional.of(new Greeting(1L, "Hi")));

    assertThat(service.findById(1L)).isEqualTo(new Greeting(1L, "Hi"));
  }

  @Test
  void findByIdThrowsWhenMissing() {
    given(repository.findById(9L)).willReturn(Optional.empty());

    assertThatThrownBy(() -> service.findById(9L))
        .isInstanceOf(GreetingNotFoundException.class)
        .hasMessage("Greeting 9 not found");
  }

  @Test
  void createSavesANewGreeting() {
    given(repository.save(new Greeting(null, "Hi"))).willReturn(new Greeting(5L, "Hi"));

    assertThat(service.create("Hi")).isEqualTo(new Greeting(5L, "Hi"));
  }
}

package org.kajip.app.address.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.kajip.app.address.client.ZipcloudClient;
import org.kajip.app.address.client.ZipcloudException;
import org.kajip.app.address.client.ZipcloudTimeoutException;
import org.kajip.app.address.domain.Address;
import org.kajip.testing.UnitTest;

@UnitTest
class AddressServiceTests {

  private static final String ZIPCODE = "1000001";

  private final ZipcloudClient client = mock(ZipcloudClient.class);
  private final AddressService service = new AddressService(client);

  @Test
  void findByZipcodeReturnsTheAddresses() {
    List<Address> addresses = List.of(new Address(ZIPCODE, "東京都", "千代田区", "千代田"));
    when(client.search(ZIPCODE)).thenReturn(addresses);

    assertThat(service.findByZipcode(ZIPCODE)).isEqualTo(addresses);
  }

  @Test
  void findByZipcodeThrowsWhenNothingMatches() {
    when(client.search("0000000")).thenReturn(List.of());

    assertThatThrownBy(() -> service.findByZipcode("0000000"))
        .isInstanceOf(AddressNotFoundException.class)
        .hasMessage("No address for zipcode 0000000");
  }

  @Test
  void findByZipcodeReportsAFailedLookup() {
    ZipcloudException failure = new ZipcloudException("down");
    when(client.search(ZIPCODE)).thenThrow(failure);

    assertThatThrownBy(() -> service.findByZipcode(ZIPCODE))
        .isInstanceOf(AddressLookupFailedException.class)
        .hasCause(failure);
  }

  @Test
  void findByZipcodeReportsATimedOutLookup() {
    when(client.search(ZIPCODE)).thenThrow(new ZipcloudTimeoutException(new RuntimeException()));

    assertThatThrownBy(() -> service.findByZipcode(ZIPCODE))
        .isInstanceOf(AddressLookupTimeoutException.class);
  }
}

package org.kajip.app.address.service;

import java.util.List;
import org.kajip.app.address.client.ZipcloudClient;
import org.kajip.app.address.client.ZipcloudException;
import org.kajip.app.address.client.ZipcloudTimeoutException;
import org.kajip.app.address.domain.Address;
import org.springframework.stereotype.Service;

/**
 * Looks up addresses by postal code. Translates the client's exceptions into this layer's own, so
 * the web layer never depends on how the lookup is done.
 */
@Service
public class AddressService {

  private final ZipcloudClient client;

  public AddressService(ZipcloudClient client) {
    this.client = client;
  }

  public List<Address> findByZipcode(String zipcode) {
    List<Address> addresses;
    try {
      addresses = client.search(zipcode);
    } catch (ZipcloudTimeoutException e) {
      throw new AddressLookupTimeoutException(e);
    } catch (ZipcloudException e) {
      throw new AddressLookupFailedException(e);
    }
    if (addresses.isEmpty()) {
      throw new AddressNotFoundException(zipcode);
    }
    return addresses;
  }
}

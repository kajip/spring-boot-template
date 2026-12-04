package org.kajip.app.address.service;

/** No address is known for the postal code. */
public class AddressNotFoundException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public AddressNotFoundException(String zipcode) {
    super("No address for zipcode " + zipcode);
  }
}

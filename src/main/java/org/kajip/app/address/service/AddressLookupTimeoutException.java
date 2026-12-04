package org.kajip.app.address.service;

/** The postal code service did not answer in time. */
public class AddressLookupTimeoutException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public AddressLookupTimeoutException(Throwable cause) {
    super("Address lookup timed out", cause);
  }
}

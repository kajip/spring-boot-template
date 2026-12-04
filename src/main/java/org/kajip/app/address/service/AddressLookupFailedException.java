package org.kajip.app.address.service;

/** The postal code service failed to answer. */
public class AddressLookupFailedException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public AddressLookupFailedException(Throwable cause) {
    super("Address lookup failed", cause);
  }
}

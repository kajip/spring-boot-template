package org.kajip.app.address.client;

/** zipcloud did not accept the connection or answer within the configured timeouts. */
public class ZipcloudTimeoutException extends ZipcloudException {

  private static final long serialVersionUID = 1L;

  public ZipcloudTimeoutException(Throwable cause) {
    super("zipcloud did not answer in time", cause);
  }
}

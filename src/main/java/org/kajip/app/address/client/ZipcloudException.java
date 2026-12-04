package org.kajip.app.address.client;

/** zipcloud failed to answer a search: an error in its body or over HTTP, or an unreadable body. */
public class ZipcloudException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public ZipcloudException(String message) {
    super(message);
  }

  public ZipcloudException(String message, Throwable cause) {
    super(message, cause);
  }
}

package org.kajip.app.greeting.service;

public class GreetingNotFoundException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public GreetingNotFoundException(long id) {
    super("Greeting " + id + " not found");
  }
}

package org.kajip.app.address.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

// zipcloud's own shape. It stays inside the client layer; callers only see Address.
@JsonIgnoreProperties(ignoreUnknown = true)
record ZipcloudResponse(int status, String message, List<Result> results) {

  @JsonIgnoreProperties(ignoreUnknown = true)
  record Result(String zipcode, String address1, String address2, String address3) {}
}

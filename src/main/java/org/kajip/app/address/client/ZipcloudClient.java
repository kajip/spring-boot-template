package org.kajip.app.address.client;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.List;
import org.kajip.app.address.domain.Address;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Searches zipcloud for the addresses of a postal code. */
public class ZipcloudClient {

  private static final Logger LOG = LoggerFactory.getLogger(ZipcloudClient.class);
  private static final int OK = 200;

  private final RestClient restClient;
  private final JsonMapper jsonMapper;

  public ZipcloudClient(RestClient restClient, JsonMapper jsonMapper) {
    this.restClient = restClient;
    this.jsonMapper = jsonMapper;
  }

  /** Returns every address of the zipcode, or an empty list when zipcloud knows none. */
  public List<Address> search(String zipcode) {
    ZipcloudResponse response = read(fetch(zipcode));
    // zipcloud answers HTTP 200 even for errors and reports them in the body instead.
    int status = response.status();
    if (status != OK) {
      String message = response.message();
      LOG.warn("zipcloud answered status {}: {}", status, message);
      throw new ZipcloudException("zipcloud answered status " + status);
    }
    if (response.results() == null) {
      return List.of();
    }
    return response.results().stream()
        .map(r -> new Address(r.zipcode(), r.address1(), r.address2(), r.address3()))
        .toList();
  }

  // Read as bytes: zipcloud sends UTF-8 JSON as text/plain without a charset, which the JSON
  // converters refuse and the String converter would decode as ISO-8859-1.
  private byte[] fetch(String zipcode) {
    try {
      return restClient
          .get()
          .uri(uri -> uri.path("/api/search").queryParam("zipcode", zipcode).build())
          .retrieve()
          .body(byte[].class);
    } catch (RestClientResponseException e) {
      throw new ZipcloudException("zipcloud answered HTTP " + e.getStatusCode(), e);
    } catch (ResourceAccessException e) {
      if (e.getCause() instanceof SocketTimeoutException
          || e.getCause() instanceof HttpTimeoutException) {
        throw new ZipcloudTimeoutException(e);
      }
      throw new ZipcloudException("zipcloud could not be reached", e);
    }
  }

  private ZipcloudResponse read(byte[] body) {
    if (body == null) {
      throw new ZipcloudException("zipcloud answered an empty body");
    }
    try {
      return jsonMapper.readValue(body, ZipcloudResponse.class);
    } catch (JacksonException e) {
      throw new ZipcloudException("zipcloud answered an unreadable body", e);
    }
  }
}

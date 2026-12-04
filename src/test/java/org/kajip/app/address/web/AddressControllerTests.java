package org.kajip.app.address.web;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.kajip.app.address.domain.Address;
import org.kajip.app.address.service.AddressLookupFailedException;
import org.kajip.app.address.service.AddressLookupTimeoutException;
import org.kajip.app.address.service.AddressNotFoundException;
import org.kajip.app.address.service.AddressService;
import org.kajip.testing.UnitTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(AddressController.class)
@UnitTest
class AddressControllerTests {

  private static final String ZIPCODE = "1000001";
  private static final String URL = "/addresses/{zipcode}";

  @Autowired private MockMvc mockMvc;
  @MockitoBean private AddressService service;

  private ResultActions lookUp(String zipcode) throws Exception {
    return mockMvc.perform(get(URL, zipcode));
  }

  @Test
  void addressesReturnsTheList() throws Exception {
    given(service.findByZipcode(ZIPCODE))
        .willReturn(List.of(new Address(ZIPCODE, "東京都", "千代田区", "千代田")));

    lookUp(ZIPCODE)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].zipcode").value(ZIPCODE))
        .andExpect(jsonPath("$[0].prefecture").value("東京都"))
        .andExpect(jsonPath("$[0].city").value("千代田区"))
        .andExpect(jsonPath("$[0].town").value("千代田"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"123", "12345678", "abcdefg", "100-0001"})
  void addressesRejectsMalformedZipcodes(String zipcode) throws Exception {
    lookUp(zipcode)
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    verifyNoInteractions(service);
  }

  @Test
  void addressesReturnsProblemWhenNothingMatches() throws Exception {
    given(service.findByZipcode(ZIPCODE)).willThrow(new AddressNotFoundException(ZIPCODE));

    lookUp(ZIPCODE)
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("Address not found"))
        .andExpect(jsonPath("$.detail").value("No address for zipcode " + ZIPCODE));
  }

  @Test
  void addressesReturnsBadGatewayWhenLookupFails() throws Exception {
    given(service.findByZipcode(ZIPCODE))
        .willThrow(new AddressLookupFailedException(new RuntimeException("secret")));

    lookUp(ZIPCODE)
        .andExpect(status().isBadGateway())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("Address lookup failed"))
        .andExpect(jsonPath("$.detail").value("The postal code service failed."));
  }

  @Test
  void addressesReturnsGatewayTimeoutWhenLookupTimesOut() throws Exception {
    given(service.findByZipcode(ZIPCODE))
        .willThrow(new AddressLookupTimeoutException(new RuntimeException()));

    lookUp(ZIPCODE)
        .andExpect(status().isGatewayTimeout())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("Address lookup timed out"))
        .andExpect(jsonPath("$.detail").value("The postal code service did not answer in time."));
  }
}

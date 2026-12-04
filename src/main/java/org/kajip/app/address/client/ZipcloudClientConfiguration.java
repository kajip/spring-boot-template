package org.kajip.app.address.client;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ZipcloudProperties.class)
class ZipcloudClientConfiguration {

  /** Points the builder at zipcloud with its timeouts; tests reuse it before binding a mock. */
  static RestClient.Builder configure(RestClient.Builder builder, ZipcloudProperties properties) {
    return builder
        .baseUrl(properties.baseUrl().toString())
        .requestFactory(
            ClientHttpRequestFactoryBuilder.detect()
                .build(
                    HttpClientSettings.defaults()
                        .withTimeouts(properties.connectTimeout(), properties.readTimeout())));
  }

  @Bean
  ZipcloudClient zipcloudClient(
      RestClient.Builder builder, ZipcloudProperties properties, JsonMapper jsonMapper) {
    return new ZipcloudClient(configure(builder, properties).build(), jsonMapper);
  }
}

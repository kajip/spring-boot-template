package org.kajip.app.address.client;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Where zipcloud lives and how long to wait for it; defaults are in application.properties. */
@ConfigurationProperties("zipcloud")
public record ZipcloudProperties(URI baseUrl, Duration connectTimeout, Duration readTimeout) {}

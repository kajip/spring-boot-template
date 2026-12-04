package org.kajip.testing;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * An integration test that reaches the app only over HTTP, so it can run against a deployment as
 * well as locally. Declare a {@code RestTestClient} parameter to receive a client for the app.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@IntegrationTest
@Tag("endpoint")
@ExtendWith(EndpointTestExtension.class)
public @interface EndpointTest {}

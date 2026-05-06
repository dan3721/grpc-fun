package com.example.orders.config;

import org.apache.coyote.http2.Http2Protocol;
import org.springframework.boot.tomcat.TomcatConnectorCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Enables HTTP/2 cleartext (h2c) on the main Tomcat connector via the standard
 * HTTP/1.1 → h2c upgrade path, so clients can keep using {@code http://} URLs.
 */
@Configuration
public class TomcatHttp2Config {

    @Bean
    public TomcatConnectorCustomizer tomcatHttp2UpgradeProtocol() {
        return connector -> connector.addUpgradeProtocol(new Http2Protocol());
    }
}

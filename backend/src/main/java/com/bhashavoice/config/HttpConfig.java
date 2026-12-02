package com.bhashavoice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;

@Configuration
public class HttpConfig {

    /** RestClient for Sarvam. The auth header is added per request so it never sits in shared defaults or logs. */
    @Bean
    RestClient sarvamRestClient(RestClient.Builder builder, SarvamProperties props) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(props.connectTimeout()).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(props.readTimeout());
        return builder.baseUrl(props.baseUrl()).requestFactory(factory).build();
    }
}

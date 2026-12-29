package com.intor.watchtime.config.auth;

import com.intor.watchtime.exception.IdentityProviderException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.converter.FormHttpMessageConverter;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.endpoint.RestClientClientCredentialsTokenResponseClient;
import org.springframework.security.oauth2.client.http.OAuth2ErrorResponseErrorHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.client.OAuth2ClientHttpRequestInterceptor;
import org.springframework.security.oauth2.core.http.converter.OAuth2AccessTokenResponseHttpMessageConverter;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class Auth0ClientConfig {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);

    @Bean
    public Auth0Client auth0Client(
            @Value("${spring.security.oauth2.client.provider.auth0.issuer-uri}") String issuerUri) {
        RestClient restClient = RestClient.builder()
                .baseUrl(issuerUri)
                .requestFactory(requestFactory())
                .defaultStatusHandler(HttpStatusCode::isError, (_, res) -> {
                    throw new IdentityProviderException("Auth0 error: " + res.getStatusCode());
                })
                .build();

        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(Auth0Client.class);
    }

    @Bean
    public Auth0ManagementClient auth0ManagementClient(
            ClientRegistrationRepository registrations,
            OAuth2AuthorizedClientService authorizedClients,
            @Value("${spring.security.oauth2.client.provider.auth0.issuer-uri}") String issuerUri,
            @Value("${auth0.management.audience}") String audience) {

        OAuth2ClientHttpRequestInterceptor tokenInterceptor = new OAuth2ClientHttpRequestInterceptor(
                clientManager(registrations, authorizedClients, audience));
        tokenInterceptor.setClientRegistrationIdResolver(_ -> "auth0-management");

        RestClient restClient = RestClient.builder()
                .baseUrl(issuerUri)
                .requestFactory(requestFactory())
                .requestInterceptor(tokenInterceptor)
                .defaultStatusHandler(HttpStatusCode::isError, (_, res) -> {
                    throw new IdentityProviderException("Auth0 error: " + res.getStatusCode());
                })
                .build();

        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(Auth0ManagementClient.class);
    }

    private static OAuth2AuthorizedClientManager clientManager(
            ClientRegistrationRepository registrations,
            OAuth2AuthorizedClientService authorizedClients,
            String audience) {

        RestClientClientCredentialsTokenResponseClient tokenClient = new RestClientClientCredentialsTokenResponseClient();
        tokenClient.setRestClient(tokenRestClient());
        tokenClient.addParametersConverter(_ -> {
            MultiValueMap<String, String> parameters = new LinkedMultiValueMap<>();
            parameters.add("audience", audience);
            return parameters;
        });

        AuthorizedClientServiceOAuth2AuthorizedClientManager manager =
                new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, authorizedClients);
        manager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder()
                .clientCredentials(credentials -> credentials.accessTokenResponseClient(tokenClient))
                .build());
        return manager;
    }

    private static RestClient tokenRestClient() {
        OAuth2ErrorResponseErrorHandler errorHandler = new OAuth2ErrorResponseErrorHandler();
        return RestClient.builder()
                .requestFactory(requestFactory())
                .configureMessageConverters(converters -> converters
                        .addCustomConverter(new FormHttpMessageConverter())
                        .addCustomConverter(new OAuth2AccessTokenResponseHttpMessageConverter()))
                .defaultStatusHandler(HttpStatusCode::isError, (request, response) ->
                        errorHandler.handleError(request.getURI(), request.getMethod(), response))
                .build();
    }

    private static ClientHttpRequestFactory requestFactory() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(READ_TIMEOUT);
        return factory;
    }
}

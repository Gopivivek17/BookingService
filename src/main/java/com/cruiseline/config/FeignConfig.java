package com.cruiseline.config;

import feign.RequestInterceptor;
import feign.Retryer;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Cross-cutting Feign behaviour for outgoing service-to-service calls.
 *
 * Forwards the gateway-provided identity headers (X-User-*) to the downstream
 * service, so the downstream authenticates the call as the same user. (The JWT
 * is validated once, at the gateway; internal hops carry the trusted headers.)
 * Plus a light retry so a brief downstream hiccup doesn't fail the operation.
 */
@Configuration
public class FeignConfig {

    @Bean
    public RequestInterceptor identityForwardingInterceptor() {
        return template -> {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                HttpServletRequest request = attrs.getRequest();
                forward(request, template, "X-User-Id");
                forward(request, template, "X-User-Email");
                forward(request, template, "X-User-Role");
            }
        };
    }

    private static void forward(HttpServletRequest request, feign.RequestTemplate template, String header) {
        String value = request.getHeader(header);
        if (value != null && !value.isBlank()) {
            template.header(header, value);
        }
    }

    @Bean
    public Retryer feignRetryer() {
        return new Retryer.Default(500, 2000, 3);
    }
}

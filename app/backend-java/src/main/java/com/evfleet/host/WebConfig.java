package com.evfleet.host;

import com.evfleet.api.query.StrictQueryInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Gan interceptor cua tang api. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final StrictQueryInterceptor strictQuery;

    public WebConfig(StrictQueryInterceptor strictQuery) {
        this.strictQuery = strictQuery;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(strictQuery);
    }
}

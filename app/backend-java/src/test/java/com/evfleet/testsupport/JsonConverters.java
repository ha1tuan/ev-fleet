package com.evfleet.testsupport;

import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

/**
 * Bo doi JSON cho MockMvc dung kieu {@code standaloneSetup}.
 *
 * <p>Kieu do khong nap cau hinh Jackson trong {@code application.yaml}, nen neu khong dat lai thi ten
 * truong ra camelCase ({@code groupCode}) chu khong phai snake_case ({@code group_code}) nhu API that.
 */
public final class JsonConverters {

    /** Giong {@code spring.jackson.property-naming-strategy: SNAKE_CASE} trong application.yaml. */
    public static JacksonJsonHttpMessageConverter snakeCase() {
        return new JacksonJsonHttpMessageConverter(
                JsonMapper.builder()
                        .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                        .build());
    }

    private JsonConverters() {}
}

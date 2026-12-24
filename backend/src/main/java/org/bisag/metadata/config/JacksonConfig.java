package org.bisag.metadata.config;

import java.util.List;

import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.fasterxml.jackson.core.StreamReadConstraints;

@Configuration
public class JacksonConfig implements WebMvcConfigurer {

    static {
        try {
            StreamReadConstraints constraints = StreamReadConstraints.builder()
                    .maxStringLength(500_000_000)
                    .maxNestingDepth(5000)
                    .build();
            StreamReadConstraints.overrideDefaultStreamReadConstraints(constraints);
        } catch (Throwable ignored) {
        }
    }

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer jacksonCustomizer() {
        return builder -> {
            StreamReadConstraints constraints = StreamReadConstraints.builder()
                    .maxStringLength(500_000_000)
                    .maxNestingDepth(5000)
                    .build();
            builder.postConfigurer(objectMapper -> {
                objectMapper.getFactory().setStreamReadConstraints(constraints);
            });
        };
    }

    @Override
    public void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
        StreamReadConstraints constraints = StreamReadConstraints.builder()
                .maxStringLength(500_000_000)
                .maxNestingDepth(5000)
                .build();
        for (HttpMessageConverter<?> converter : converters) {
            if (converter instanceof MappingJackson2HttpMessageConverter jacksonConverter) {
                jacksonConverter.getObjectMapper().getFactory().setStreamReadConstraints(constraints);
            }
        }
    }
}

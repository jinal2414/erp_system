package org.bisag.metadata.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.config.annotation.ContentNegotiationConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void configureContentNegotiation(@NonNull ContentNegotiationConfigurer configurer) {
        @SuppressWarnings("null")
        MediaType geoJsonType = MediaType.parseMediaType("application/geo+json");
        @SuppressWarnings("null")
        MediaType gmlType = MediaType.parseMediaType("application/gml+xml");

        configurer
                .favorParameter(false)
                .ignoreAcceptHeader(false)
                .defaultContentType(MediaType.APPLICATION_JSON)
                .mediaType("json", MediaType.APPLICATION_JSON)
                .mediaType("geojson", geoJsonType)
                .mediaType("html", MediaType.TEXT_HTML)
                .mediaType("gml", gmlType);
    }
}

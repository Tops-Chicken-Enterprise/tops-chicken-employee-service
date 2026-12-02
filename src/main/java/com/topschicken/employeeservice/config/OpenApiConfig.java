package com.topschicken.employeeservice.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME_NAME = "bearerAuth";

    @Bean
    public OpenAPI topsChickenEmployeeOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("TopsChicken ERP - Employee Service API")
                        .version("1.0.0")
                        .description("Core HR, Biosecurity, Medical, Vaccination, and Document Management Microservice " +
                                "integrated with WSO2 Identity Server 7.3.0 and Azure Blob Storage.")
                        .contact(new Contact()
                                .name("TopsChicken ERP Engineering")
                                .email("engineering@topschicken.com")))
                .servers(List.of(
                        new Server().url("http://localhost:8081/api/v1").description("Local Development Server")
                ))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME_NAME, new SecurityScheme()
                                .name(SECURITY_SCHEME_NAME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("OAuth2 JWT Access Token issued by WSO2 Identity Server 7.3.0")));
    }
}
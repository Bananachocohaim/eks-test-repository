package com.example.ekstest.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

	@Bean
	public OpenAPI eksTestOpenApi() {
		return new OpenAPI()
				.info(new Info()
						.title("EKS Test Backend API")
						.description("Amazon EKS 관측 가능성(observability) 실습용 Spring Boot 백엔드 API")
						.version("v1"));
	}
}

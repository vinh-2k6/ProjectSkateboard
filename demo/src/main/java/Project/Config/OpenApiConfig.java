package Project.Config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI projectSkateBoardOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("ProjectSkateBoard API")
                        .version("1.0.0")
                        .description("API docs cho ProjectSkateBoard — hỗ trợ song song /api/v1 (GET /api/v1/products đã deprecated) và /api/v2."));
    }

    @Bean
    public GroupedOpenApi v1ApiGroup() {
        return GroupedOpenApi.builder()
                .group("v1")
                .displayName("API v1 (Current / Deprecating Products List)")
                .pathsToMatch("/api/v1/**")
                .build();
    }

    @Bean
    public GroupedOpenApi v2ApiGroup() {
        return GroupedOpenApi.builder()
                .group("v2")
                .displayName("API v2 (Products Structured Schema)")
                .pathsToMatch("/api/v2/**")
                .build();
    }
}

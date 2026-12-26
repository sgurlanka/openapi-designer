# OpenAPI Designer

A small Spring Boot web application for describing one API operation in a browser and generating an OpenAPI 3.0.3 YAML contract plus Java starter files. Add request headers in the designer; they are emitted as OpenAPI `in: header` parameters and included in the generated controller and service signatures.

## Run

Requires Java 17+ and Maven 3.8+.

```bash
mvn spring-boot:run
```

Open [http://localhost:8080](http://localhost:8080). Edit the API metadata, operation, DTO names and fields, then select **Generate OpenAPI and Java preview**. The YAML tab can be downloaded as `openapi.yaml`; the Java tab shows the request/response DTOs, a service interface and a controller skeleton.

## API

`POST /api/generate` accepts the design JSON from the UI and returns `{ "yaml": "...", "files": { "CustomerController.java": "..." } }`. Supported field types are `String`, `Integer`, `Long`, `Double`, `Boolean`, `LocalDate` and `LocalDateTime`.

The generated Java files are starter previews. Add them to a Spring project with the corresponding package structure and implement the service interface before using the endpoint in production.

## OpenAPI Generator configuration

If you use OpenAPI Generator to create additional code from the downloaded YAML, pass `openapi-generator-config.yaml` to that generator. It explicitly sets `generateJsonIncludeAnnotations` and `generateJsonSetterNullsAnnotations` to `false`, silencing the related warnings while preserving the existing behavior. For the CLI, add `-c openapi-generator-config.yaml`. For the Maven plugin, put both settings under its `<configOptions>` element.

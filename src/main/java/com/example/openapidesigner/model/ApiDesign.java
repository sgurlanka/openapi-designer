package com.example.openapidesigner.model;

import java.util.List;

public record ApiDesign(
        String apiName,
        String description,
        String version,
        String serverUrl,
        String basePackage,
        String controllerClass,
        String serviceClass,
        String endpointPath,
        String httpMethod,
        String operationId,
        String summary,
        String requestClass,
        String responseClass,
        List<Field> requestFields,
        List<Field> responseFields,
        List<Header> headers
) {
    public record Field(String name, String type, boolean required, String description) {}
    public record Header(String name, String type, boolean required, String description) {}
}

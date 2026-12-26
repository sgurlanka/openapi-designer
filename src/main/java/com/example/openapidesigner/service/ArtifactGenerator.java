package com.example.openapidesigner.service;

import com.example.openapidesigner.model.ApiDesign;
import com.example.openapidesigner.model.ApiDesign.Field;
import com.example.openapidesigner.model.ApiDesign.Header;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class ArtifactGenerator {
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Map<String, String> OPENAPI_TYPES = Map.of(
            "String", "string", "Integer", "integer", "Long", "integer", "Double", "number",
            "Boolean", "boolean", "LocalDate", "string", "LocalDateTime", "string");

    public Map<String, Object> generate(ApiDesign d) {
        validate(d);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("yaml", yaml(d));
        result.put("files", javaFiles(d));
        return result;
    }

    private void validate(ApiDesign d) {
        if (d == null) throw new IllegalArgumentException("Design is required.");
        required(d.apiName(), "API name"); required(d.version(), "Version"); required(d.endpointPath(), "Endpoint path");
        required(d.httpMethod(), "HTTP method"); required(d.operationId(), "Operation ID");
        if (!d.endpointPath().startsWith("/")) throw new IllegalArgumentException("Endpoint path must start with '/'.");
        if (!Set.of("GET", "POST", "PUT", "PATCH", "DELETE").contains(d.httpMethod().toUpperCase(Locale.ROOT)))
            throw new IllegalArgumentException("Choose a supported HTTP method.");
        if (!IDENTIFIER.matcher(d.operationId()).matches()) throw new IllegalArgumentException("Operation ID must be a Java method identifier.");
        checkClass(d.controllerClass(), "Controller class"); checkClass(d.serviceClass(), "Service class");
        checkClass(d.requestClass(), "Request class"); checkClass(d.responseClass(), "Response class");
        if (d.basePackage() == null || !d.basePackage().matches("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*"))
            throw new IllegalArgumentException("Enter a valid Java package name.");
        checkFields(d.requestFields()); checkFields(d.responseFields());
        checkHeaders(d.headers());
        if (d.requestFields() != null && !d.requestFields().isEmpty() && Set.of("GET", "DELETE").contains(d.httpMethod().toUpperCase(Locale.ROOT)))
            throw new IllegalArgumentException("GET and DELETE operations cannot have a JSON request body in this generator.");
    }

    private void checkFields(List<Field> fields) {
        if (fields == null) return;
        Set<String> names = new HashSet<>();
        for (Field f : fields) {
            if (f == null) throw new IllegalArgumentException("Fields cannot be empty rows.");
            required(f.name(), "Field name");
            if (!IDENTIFIER.matcher(f.name()).matches()) throw new IllegalArgumentException("Field names must be Java identifiers.");
            if (!names.add(f.name())) throw new IllegalArgumentException("Field names must be unique within each object.");
            if (!OPENAPI_TYPES.containsKey(f.type())) throw new IllegalArgumentException("Choose a supported field type.");
        }
    }
    private void checkHeaders(List<Header> headers) {
        if (headers == null) return;
        Set<String> names = new HashSet<>();
        Set<String> variables = new HashSet<>();
        for (Header h : headers) {
            if (h == null) throw new IllegalArgumentException("Headers cannot be empty rows.");
            required(h.name(), "Header name");
            if (!h.name().matches("[!#$%&'*+.^_`|~0-9A-Za-z-]+")) throw new IllegalArgumentException("Enter a valid HTTP header name.");
            if (!names.add(h.name().toLowerCase(Locale.ROOT))) throw new IllegalArgumentException("Header names must be unique (case-insensitive).");
            if (!OPENAPI_TYPES.containsKey(h.type())) throw new IllegalArgumentException("Choose a supported header type.");
            if (!variables.add(headerVariable(h.name()))) throw new IllegalArgumentException("Header names must map to unique Java parameter names.");
        }
    }
    private void checkClass(String name, String label) {
        required(name, label);
        if (!IDENTIFIER.matcher(name).matches()) throw new IllegalArgumentException(label + " must be a Java class name.");
    }
    private void required(String s, String label) { if (s == null || s.isBlank()) throw new IllegalArgumentException(label + " is required."); }

    private String yaml(ApiDesign d) {
        String method = d.httpMethod().toLowerCase(Locale.ROOT);
        StringBuilder y = new StringBuilder("openapi: 3.0.3\ninfo:\n  title: ").append(q(d.apiName()))
                .append("\n  version: ").append(q(d.version())).append("\n");
        if (d.description() != null && !d.description().isBlank()) y.append("  description: ").append(q(d.description())).append("\n");
        if (d.serverUrl() != null && !d.serverUrl().isBlank()) y.append("servers:\n  - url: ").append(q(d.serverUrl())).append("\n");
        y.append("paths:\n  ").append(q(d.endpointPath())).append(":\n    ").append(method).append(":\n      operationId: ").append(q(d.operationId())).append("\n");
        if (d.summary() != null && !d.summary().isBlank()) y.append("      summary: ").append(q(d.summary())).append("\n");
        if (d.headers() != null && !d.headers().isEmpty()) {
            y.append("      parameters:\n");
            for (Header h : d.headers()) {
                y.append("        - in: header\n          name: ").append(q(h.name())).append("\n          required: ").append(h.required()).append("\n          schema:\n            type: ").append(OPENAPI_TYPES.get(h.type())).append("\n");
                if (h.type().equals("LocalDate")) y.append("            format: date\n");
                if (h.type().equals("LocalDateTime")) y.append("            format: date-time\n");
                if (h.description() != null && !h.description().isBlank()) y.append("          description: ").append(q(h.description())).append("\n");
            }
        }
        if (d.requestFields() != null && !d.requestFields().isEmpty()) {
            y.append("      requestBody:\n        required: true\n        content:\n          application/json:\n            schema:\n              $ref: '#/components/schemas/").append(d.requestClass()).append("'\n");
        }
        y.append("      responses:\n        '200':\n          description: Successful response\n");
        if (d.responseFields() != null && !d.responseFields().isEmpty()) y.append("          content:\n            application/json:\n              schema:\n                $ref: '#/components/schemas/").append(d.responseClass()).append("'\n");
        boolean hasRequest = d.requestFields() != null && !d.requestFields().isEmpty();
        boolean hasResponse = d.responseFields() != null && !d.responseFields().isEmpty();
        if (hasRequest || hasResponse) {
            y.append("components:\n  schemas:\n");
            if (hasRequest) appendSchema(y, d.requestClass(), d.requestFields());
            if (hasResponse) appendSchema(y, d.responseClass(), d.responseFields());
        }
        return y.toString();
    }
    private void appendSchema(StringBuilder y, String name, List<Field> fields) {
        y.append("    ").append(name).append(":\n      type: object\n      properties:\n");
        for (Field f : fields) {
            y.append("        ").append(q(f.name())).append(":\n          type: ").append(OPENAPI_TYPES.get(f.type())).append("\n");
            if (f.type().equals("LocalDate")) y.append("          format: date\n");
            if (f.type().equals("LocalDateTime")) y.append("          format: date-time\n");
            if (f.description() != null && !f.description().isBlank()) y.append("          description: ").append(q(f.description())).append("\n");
        }
        List<String> required = fields.stream().filter(Field::required).map(Field::name).toList();
        if (!required.isEmpty()) y.append("      required: [").append(required.stream().map(this::q).collect(Collectors.joining(", "))).append("]\n");
    }
    private String q(String value) { return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\""; }
    private String javaLiteral(String value) { return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r"); }

    private Map<String, String> javaFiles(ApiDesign d) {
        Map<String, String> files = new LinkedHashMap<>();
        String pkg = d.basePackage();
        if (d.requestFields() != null && !d.requestFields().isEmpty()) files.put(d.requestClass() + ".java", dto(pkg, d.requestClass(), d.requestFields()));
        files.put(d.responseClass() + ".java", dto(pkg, d.responseClass(), d.responseFields() == null ? List.of() : d.responseFields()));
        files.put(d.serviceClass() + ".java", "package " + pkg + ";\n\npublic interface " + d.serviceClass() + " {\n    " + d.responseClass() + " " + d.operationId() + "(" + methodArguments(d, false) + ");\n}\n");
        files.put(d.controllerClass() + ".java", controller(d));
        return files;
    }
    private String dto(String pkg, String name, List<Field> fields) {
        StringBuilder b = new StringBuilder("package ").append(pkg).append(";\n\n");
        if (fields.stream().anyMatch(f -> f.type().equals("LocalDate") || f.type().equals("LocalDateTime"))) b.append("import java.time.*;\n\n");
        b.append("public class ").append(name).append(" {\n");
        for (Field f : fields) b.append("    private ").append(f.type()).append(" ").append(f.name()).append(";\n");
        b.append("\n    public ").append(name).append("() {}\n");
        for (Field f : fields) {
            String cap = Character.toUpperCase(f.name().charAt(0)) + f.name().substring(1);
            b.append("\n    public ").append(f.type()).append(" get").append(cap).append("() { return ").append(f.name()).append("; }\n")
             .append("    public void set").append(cap).append("(").append(f.type()).append(" ").append(f.name()).append(") { this.").append(f.name()).append(" = ").append(f.name()).append("; }\n");
        }
        return b.append("}\n").toString();
    }
    private String controller(ApiDesign d) {
        boolean hasBody = d.requestFields() != null && !d.requestFields().isEmpty();
        String method = d.httpMethod().toLowerCase(Locale.ROOT);
        String annotation = switch (method) { case "get" -> "GetMapping"; case "post" -> "PostMapping"; case "put" -> "PutMapping"; case "patch" -> "PatchMapping"; default -> "DeleteMapping"; };
        return "package " + d.basePackage() + ";\n\n" +
                "import org.springframework.web.bind.annotation.*;\n\n@RestController\n@RequestMapping(\"" + javaLiteral(d.endpointPath()) + "\")\npublic class " + d.controllerClass() + " {\n" +
                "    private final " + d.serviceClass() + " service;\n\n    public " + d.controllerClass() + "(" + d.serviceClass() + " service) { this.service = service; }\n\n" +
                "    @" + annotation + "\n    public " + d.responseClass() + " " + d.operationId() + "(" + methodArguments(d, true) + ") {\n        return service." + d.operationId() + "(" + callArguments(d) + ");\n    }\n}\n";
    }
    private String methodArguments(ApiDesign d, boolean controller) {
        List<String> args = new ArrayList<>();
        if (d.requestFields() != null && !d.requestFields().isEmpty()) args.add((controller ? "@RequestBody " : "") + d.requestClass() + " request");
        if (d.headers() != null) for (Header h : d.headers()) args.add((controller ? "@RequestHeader(name = \"" + javaLiteral(h.name()) + "\", required = " + h.required() + ") " : "") + headerJavaType(h.type()) + " " + headerVariable(h.name()));
        return String.join(", ", args);
    }
    private String headerJavaType(String type) {
        return switch (type) { case "LocalDate" -> "java.time.LocalDate"; case "LocalDateTime" -> "java.time.LocalDateTime"; default -> type; };
    }
    private String callArguments(ApiDesign d) {
        List<String> args = new ArrayList<>();
        if (d.requestFields() != null && !d.requestFields().isEmpty()) args.add("request");
        if (d.headers() != null) for (Header h : d.headers()) args.add(headerVariable(h.name()));
        return String.join(", ", args);
    }
    private String headerVariable(String name) {
        StringBuilder out = new StringBuilder("header");
        boolean upper = true;
        for (char c : name.toCharArray()) {
            if (!Character.isLetterOrDigit(c)) { upper = true; continue; }
            out.append(upper ? Character.toUpperCase(c) : c);
            upper = false;
        }
        return out.toString();
    }
}

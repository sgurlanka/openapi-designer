package com.example.openapidesigner.api;

import com.example.openapidesigner.model.ApiDesign;
import com.example.openapidesigner.service.ArtifactGenerator;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class GenerateController {
    private final ArtifactGenerator generator;

    public GenerateController(ArtifactGenerator generator) { this.generator = generator; }

    @PostMapping(value = "/generate", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> generate(@RequestBody ApiDesign design) {
        return generator.generate(design);
    }
}

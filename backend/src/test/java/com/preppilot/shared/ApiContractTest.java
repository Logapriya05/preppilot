package com.preppilot.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.preppilot.IntegrationTest;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Keeps docs/api/openapi.json equal to the code. After an intended change, run with -Dopenapi.write=true. */
@IntegrationTest
class ApiContractTest {
    private static final Path SAVED = Path.of("../docs/api/openapi.json");

    @Autowired MockMvc mvc;

    @Test
    void theSavedDescriptionMatchesTheCode() throws Exception {
        JsonMapper json = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();
        JsonNode now = json.readTree(mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString());
        ((ObjectNode) now).remove("servers"); // Holds the random port of the test.
        assertThat(now.path("paths").propertyNames()).allMatch(path -> path.startsWith("/api/v1/")).hasSizeGreaterThan(40);
        if (Boolean.getBoolean("openapi.write")) {
            Files.createDirectories(SAVED.getParent());
            Files.writeString(SAVED, json.writeValueAsString(now) + "\n");
        }
        assertThat(now).isEqualTo(json.readTree(Files.readString(SAVED)));
    }
}

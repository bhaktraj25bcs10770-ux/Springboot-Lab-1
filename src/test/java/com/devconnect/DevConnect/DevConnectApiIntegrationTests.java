package com.devconnect.DevConnect;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end checks (HTTP -> controller -> service -> JPA -> H2 and back) for the
 * Developer and Project modules. Mirrors the checklist in the lab sheet / README.
 */
@SpringBootTest
@AutoConfigureMockMvc
class DevConnectApiIntegrationTests {

    private static final AtomicInteger SEQ = new AtomicInteger(1000);

    @Autowired
    private MockMvc mvc;

    // --- helpers --------------------------------------------------------------

    private static String developerJson(String name, String email, String phone, String skillsJson) {
        return """
                {"name":"%s","email":"%s","phoneNumber":"%s","bio":"Backend developer",
                 "githubUrl":"https://github.com/someone","linkedInUrl":"https://linkedin.com/in/someone",
                 "yearsOfExperience":3.5,"skills":%s}
                """.formatted(name, email, phone, skillsJson);
    }

    private long createDeveloper(String skillsJson) throws Exception {
        int n = SEQ.incrementAndGet();
        MvcResult result = mvc.perform(post("/api/v1/developers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(developerJson("Dev " + n, "dev" + n + "@example.com", "+91987650" + n, skillsJson)))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private long createProject(long ownerId, String title, String techStackJson) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","description":"A test project","githubUrl":"https://github.com/x/y",
                                 "ownerId":%d,"techStack":%s}
                                """.formatted(title, ownerId, techStackJson)))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    // --- Developer module -----------------------------------------------------

    @Test
    void developer_createRetrieveListFullAndPartialUpdate() throws Exception {
        MvcResult created = mvc.perform(post("/api/v1/developers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(developerJson("Alice", "Alice.Crud@Example.com", "+919876500001", "[\"Java\",\"java\",\"Spring Boot\"]")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value("alice.crud@example.com"))
                .andExpect(jsonPath("$.skills", contains("Java", "Spring Boot")))   // de-duplicated
                .andExpect(jsonPath("$.activeProjectCount").value(0))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.projectsOwned").doesNotExist())
                .andExpect(jsonPath("$.projectsEnrolled").doesNotExist())
                .andReturn();
        long id = ((Number) JsonPath.read(created.getResponse().getContentAsString(), "$.id")).longValue();

        mvc.perform(get("/api/v1/developers/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice"));

        mvc.perform(get("/api/v1/developers").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", hasItem((int) id)))
                .andExpect(jsonPath("$.totalElements").isNumber());

        // PUT - full replacement: omitted optional fields are cleared, skills replaced
        mvc.perform(put("/api/v1/developers/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Alice Updated","email":"alice.crud@example.com","phoneNumber":"+919876500001",
                                 "bio":"Full stack","yearsOfExperience":5,"skills":["Kotlin"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Alice Updated"))
                .andExpect(jsonPath("$.githubUrl").doesNotExist())
                .andExpect(jsonPath("$.skills", contains("Kotlin")));

        // PATCH - only bio changes, everything else stays
        mvc.perform(patch("/api/v1/developers/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bio\":\"Patched bio\",\"name\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("Patched bio"))
                .andExpect(jsonPath("$.name").value("Alice Updated"))
                .andExpect(jsonPath("$.yearsOfExperience").value(5.0))
                .andExpect(jsonPath("$.skills", contains("Kotlin")));

        // re-read from the database to confirm the patch was persisted
        mvc.perform(get("/api/v1/developers/{id}", id))
                .andExpect(jsonPath("$.bio").value("Patched bio"))
                .andExpect(jsonPath("$.name").value("Alice Updated"));
    }

    @Test
    void developer_duplicatesConflictsAndUnknownIds() throws Exception {
        mvc.perform(post("/api/v1/developers").contentType(MediaType.APPLICATION_JSON)
                        .content(developerJson("Bob", "bob.dup@example.com", "+919876500002", "[]")))
                .andExpect(status().isCreated());
        long other = createDeveloper("[]");

        // same email (different case) -> 409
        mvc.perform(post("/api/v1/developers").contentType(MediaType.APPLICATION_JSON)
                        .content(developerJson("Bob2", "BOB.DUP@example.com", "+919876500003", "[]")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        // same phone -> 409
        mvc.perform(post("/api/v1/developers").contentType(MediaType.APPLICATION_JSON)
                        .content(developerJson("Bob3", "bob3@example.com", "+919876500002", "[]")))
                .andExpect(status().isConflict());

        // PATCH another developer to an existing email -> 409
        mvc.perform(patch("/api/v1/developers/{id}", other).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bob.dup@example.com\"}"))
                .andExpect(status().isConflict());

        // unknown id -> 404 for GET / PUT / PATCH
        mvc.perform(get("/api/v1/developers/{id}", 999999)).andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/developers/{id}", 999999).contentType(MediaType.APPLICATION_JSON)
                        .content(developerJson("Nobody", "nobody@example.com", "+919876500099", "[]")))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/v1/developers/{id}", 999999).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bio\":\"x\"}"))
                .andExpect(status().isNotFound());

        // validation -> 400 with field errors
        mvc.perform(post("/api/v1/developers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.email").exists());

        // PATCH blank required field -> 400
        mvc.perform(patch("/api/v1/developers/{id}", other).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bio\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void developer_skillSearch() throws Exception {
        long rustDev = createDeveloper("[\"RustLang\",\"Go\"]");
        createDeveloper("[\"Python\"]");

        mvc.perform(get("/api/v1/developers/search").param("skill", "rustlang"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(rustDev));

        mvc.perform(get("/api/v1/developers/search").param("skill", "COBOL-NOPE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mvc.perform(get("/api/v1/developers/search"))
                .andExpect(status().isBadRequest());
    }

    // --- Project module -------------------------------------------------------

    @Test
    void project_createRetrieveListFullAndPartialUpdate() throws Exception {
        long owner = createDeveloper("[]");

        MvcResult created = mvc.perform(post("/api/v1/projects").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"DevConnect","description":"Dev network","githubUrl":"https://github.com/a/b",
                                 "ownerId":%d,"techStack":["Java","PostgreSQL"]}
                                """.formatted(owner)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.owner.id").value(owner))
                .andExpect(jsonPath("$.owner.skills").doesNotExist())       // bounded summary only
                .andExpect(jsonPath("$.memberCount").value(1))             // owner registered as member
                .andExpect(jsonPath("$.techStack", contains("Java", "PostgreSQL")))
                .andExpect(jsonPath("$.members").doesNotExist())
                .andReturn();
        long id = ((Number) JsonPath.read(created.getResponse().getContentAsString(), "$.id")).longValue();

        mvc.perform(get("/api/v1/projects/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("DevConnect"));

        mvc.perform(get("/api/v1/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) id)));

        mvc.perform(get("/api/v1/developers/{id}", owner))
                .andExpect(jsonPath("$.activeProjectCount").value(1));

        // PUT - githubUrl omitted -> cleared; tech stack replaced; owner unchanged
        mvc.perform(put("/api/v1/projects/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"DevConnect v2\",\"description\":\"Rewritten\",\"techStack\":[\"Kotlin\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("DevConnect v2"))
                .andExpect(jsonPath("$.githubUrl").doesNotExist())
                .andExpect(jsonPath("$.techStack", contains("Kotlin")))
                .andExpect(jsonPath("$.owner.id").value(owner));

        // PATCH - only githubUrl; title/description/techStack stay
        mvc.perform(patch("/api/v1/projects/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"githubUrl\":\"https://github.com/a/v2\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.githubUrl").value("https://github.com/a/v2"))
                .andExpect(jsonPath("$.title").value("DevConnect v2"))
                .andExpect(jsonPath("$.description").value("Rewritten"))
                .andExpect(jsonPath("$.techStack", contains("Kotlin")));
    }

    @Test
    void project_searchByDeveloperDuplicatesAndUnknownIds() throws Exception {
        long owner = createDeveloper("[]");
        long idle = createDeveloper("[]");
        long p1 = createProject(owner, "Search One", "[\"ElixirLang\"]");
        createProject(owner, "Search Two", "[\"Haskell\"]");

        mvc.perform(get("/api/v1/projects/search").param("skill", "elixirlang"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(p1));

        mvc.perform(get("/api/v1/projects/search").param("skill", "nothing-matches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // owner is both owner and OWNER member -> each project must appear once
        mvc.perform(get("/api/v1/projects/developers/{id}", owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mvc.perform(get("/api/v1/projects/developers/{id}", idle))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mvc.perform(get("/api/v1/projects/developers/{id}", 999999))
                .andExpect(status().isNotFound());

        // duplicate title for the same owner -> 409 (create and update)
        mvc.perform(post("/api/v1/projects").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"search one\",\"description\":\"d\",\"ownerId\":%d}".formatted(owner)))
                .andExpect(status().isConflict());
        mvc.perform(patch("/api/v1/projects/{id}", p1).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Search Two\"}"))
                .andExpect(status().isConflict());

        // unknown owner -> 404; unknown project -> 404
        mvc.perform(post("/api/v1/projects").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Orphan\",\"description\":\"d\",\"ownerId\":999999}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/projects/{id}", 999999)).andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/projects/{id}", 999999).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"t\",\"description\":\"d\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/v1/projects/{id}", 999999).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"t\"}"))
                .andExpect(status().isNotFound());
    }
}

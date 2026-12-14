package cl.consultores.meta;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import cl.consultores.support.ImportApiSecurity;

@WebMvcTest(MetaController.class)
@ImportApiSecurity
@TestPropertySource(properties = "app.environment=test")
class MetaControllerTest {

    @Autowired
    MockMvc mvc;

    @Test
    void returnsAppMetadata() throws Exception {
        mvc.perform(get("/api/v1/meta"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("consultores-api"))
                .andExpect(jsonPath("$.environment").value("test"))
                .andExpect(jsonPath("$.demo").value(false))
                .andExpect(jsonPath("$.locales[0]").value("es-CL"))
                .andExpect(jsonPath("$.currency").value("CLP"));
    }
}

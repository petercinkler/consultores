package cl.consultores.meta;

import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public, unauthenticated metadata used by the front end shell (footer version, supported locales).
 */
@RestController
@RequestMapping("/api/v1/meta")
class MetaController {

    private final String version;
    private final String environment;
    private final boolean demo;

    MetaController(ObjectProvider<BuildProperties> buildProperties,
                   @Value("${app.environment}") String environment, Environment springEnvironment) {
        BuildProperties build = buildProperties.getIfAvailable();
        this.version = build != null ? build.getVersion() : "dev";
        this.environment = environment;
        this.demo = springEnvironment.matchesProfiles("demo");
    }

    @GetMapping
    MetaResponse meta() {
        return new MetaResponse("consultores-api", version, environment, demo, List.of("es-CL", "en"), "CLP");
    }

    /** {@code demo} is true when the seeded demo accounts exist; the login page then offers them. */
    record MetaResponse(String name, String version, String environment, boolean demo, List<String> locales,
            String currency) {
    }
}

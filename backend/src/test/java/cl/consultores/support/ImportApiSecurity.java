package cl.consultores.support;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.context.annotation.Import;

import cl.consultores.auth.JwtConfig;
import cl.consultores.auth.SecurityConfig;
import cl.consultores.shared.TimeConfig;

/** Brings the real security rules into @WebMvcTest slices, which do not load @Configuration classes. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Import({ SecurityConfig.class, JwtConfig.class, TimeConfig.class })
public @interface ImportApiSecurity {
}

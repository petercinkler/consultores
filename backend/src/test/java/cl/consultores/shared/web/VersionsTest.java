package cl.consultores.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class VersionsTest {

    @Test
    void theLoadedVersionPasses() {
        assertThatCode(() -> Versions.check(3L, 3)).doesNotThrowAnyException();
    }

    @Test
    void aStaleVersionIsAConflict() {
        assertThatThrownBy(() -> Versions.check(2L, 3))
                .isInstanceOfSatisfying(ConflictException.class, ex -> {
                    assertThat(ex.code()).isEqualTo("conflict.stale");
                    assertThat(ex.status()).isEqualTo(HttpStatus.CONFLICT);
                });
    }

    @Test
    void aMissingVersionIsRefusedRatherThanSkipped() {
        assertThatThrownBy(() -> Versions.check(null, 3))
                .isInstanceOfSatisfying(BadRequestException.class, ex -> {
                    assertThat(ex.code()).isEqualTo("version.required");
                    assertThat(ex.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                });
    }
}

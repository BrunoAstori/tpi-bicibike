package ar.edu.utnfc.backend.commons;

import static org.assertj.core.api.Assertions.assertThat;

import ar.edu.utnfc.backend.commons.error.GlobalExceptionHandler;
import ar.edu.utnfc.backend.commons.seguridad.SeguridadErrorHandler;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import tools.jackson.databind.json.JsonMapper;

class CommonsAutoConfigurationTest {

    @Test
    void estaDeclaradaParaQueSpringBootLaEncuentre() {
        assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()).getCandidates())
                .contains(CommonsAutoConfiguration.class.getName());
    }

    @Test
    void registraLosHandlersYElConvertidorDeJwt() {
        new ApplicationContextRunner()
                .withBean(JsonMapper.class, () -> JsonMapper.builder().build())
                .withConfiguration(AutoConfigurations.of(CommonsAutoConfiguration.class))
                .run(contexto -> {
                    assertThat(contexto).hasSingleBean(GlobalExceptionHandler.class);
                    assertThat(contexto).hasSingleBean(SeguridadErrorHandler.class);
                    assertThat(contexto).hasSingleBean(JwtAuthenticationConverter.class);
                });
    }
}

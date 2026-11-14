package ar.edu.utnfc.backend.inscripciones;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling   // F08: tarea programada que vence las inscripciones impagas
public class MsInscripcionesApplication {

    public static void main(String[] args) {
        SpringApplication.run(MsInscripcionesApplication.class, args);
    }
}

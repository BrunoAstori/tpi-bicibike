package ar.edu.utnfc.backend.resultados;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling   // RN17: tarea programada que cierra el cronometraje al vencer el tiempo límite
public class MsResultadosApplication {

    public static void main(String[] args) {
        SpringApplication.run(MsResultadosApplication.class, args);
    }
}

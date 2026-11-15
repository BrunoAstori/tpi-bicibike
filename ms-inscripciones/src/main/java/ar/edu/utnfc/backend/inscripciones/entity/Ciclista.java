package ar.edu.utnfc.backend.inscripciones.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDate;
import java.time.Period;

/** Perfil del ciclista (F01). La cuenta y la contraseña están en Keycloak; acá se une por el sub del token. */
@Entity
public class Ciclista {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String keycloakId;

    @Column(nullable = false, unique = true)
    private String documento;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private String apellido;

    private LocalDate fechaNacimiento;

    @Enumerated(EnumType.STRING)
    @Column(length = 1)
    private Genero genero;

    private String email;

    protected Ciclista() {
    }

    public Ciclista(String keycloakId, String email) {
        this.keycloakId = keycloakId;
        this.email = email;
    }

    public void modificar(String documento, String nombre, String apellido, LocalDate fechaNacimiento, Genero genero) {
        this.documento = documento;
        this.nombre = nombre;
        this.apellido = apellido;
        this.fechaNacimiento = fechaNacimiento;
        this.genero = genero;
    }

    /** RN02: para asignar la categoría hacen falta la fecha de nacimiento y el género. */
    public boolean perfilCompleto() {
        return fechaNacimiento != null && genero != null;
    }

    /** RN04: edad cumplida a la fecha de corte (por defecto, el 31/12 del año de la carrera). */
    public int edadAl(LocalDate fechaCorte) {
        return Period.between(fechaNacimiento, fechaCorte).getYears();
    }

    public Long getId() {
        return id;
    }

    public String getKeycloakId() {
        return keycloakId;
    }

    public String getDocumento() {
        return documento;
    }

    public String getNombre() {
        return nombre;
    }

    public String getApellido() {
        return apellido;
    }

    public LocalDate getFechaNacimiento() {
        return fechaNacimiento;
    }

    public Genero getGenero() {
        return genero;
    }

    public String getEmail() {
        return email;
    }
}

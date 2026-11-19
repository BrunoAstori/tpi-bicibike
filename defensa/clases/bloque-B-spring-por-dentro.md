# Bloque B — Spring por dentro, sobre tu código (sábado, 1:30 h)

Objetivo: abrir cualquier endpoint de ms-carreras y explicar qué pasa desde que llega el pedido hasta que vuelve la respuesta.
Apuntes de base: 15 (Intro Spring), 16 (Spring Data), 13 (JPA, solo anotaciones), 17 (transversales: validación y errores).
Tené abierto `ms-carreras/src/main/java/ar/edu/utnfc/backend/carreras/`.

---

## 1. Las tres capas (Apunte 15) (15 min)
```
Pedido HTTP → Controller → Service → Repository → Base de datos
               (HTTP)      (reglas)    (datos)
```
| Capa | Responsabilidad | En tu código |
|---|---|---|
| Controller | Recibe HTTP, valida el formato, devuelve el código | `controller/CarreraController` |
| Service | **Reglas de negocio** | `service/CarreraService` |
| Repository | Leer y guardar en la base | `repository/CarreraRepository` |

**Por qué separar:** si las reglas estuvieran en el controller, no se podrían probar sin levantar HTTP, y quedarían mezcladas con detalles web. La rúbrica (TEC-01) lo pide explícitamente.

### Recorrido real: publicar una carrera
1. Llega `PATCH /api/carreras/5/publicacion`.
2. `CarreraController.publicar(id)` no decide nada: llama a `carreraService.publicar(id)`.
3. `CarreraService.publicar`:
   - `buscarBorrador(id)`: si no existe → `RecursoNoEncontradoException` (404); si ya está publicada → `ConflictoException` (409).
   - Si no tiene categorías → `ReglaDeNegocioException` (422).
   - Si no tiene tandas, o hay categorías sin tanda → 422.
   - Si todo bien: `carrera.setEstado(PUBLICADA)`.
4. Vuelve un `CarreraResponse` y Spring lo convierte a JSON con 200.

**Ejercicio:** hacé el mismo recorrido con `POST /api/circuitos` (`CircuitoController` → `CircuitoService.crear` → `OsrmClient.trazar`).

---

## 2. Inyección de dependencias (Apunte 15) (10 min)
Nadie hace `new CarreraService(...)`. Spring crea los objetos (**beans**) y se los pasa a quien los necesita por el **constructor**:
```java
public CarreraController(CarreraService carreraService) {
    this.carreraService = carreraService;
}
```
- `@RestController`, `@Service`, `@Component`, `@Configuration` le dicen a Spring "creá esto y administralo".
- **Por qué por constructor:** los campos quedan `final`, se ve claro qué necesita cada clase y en los tests podés pasar mocks a mano (lo hace `CarreraServiceTest`).

---

## 3. Entidades JPA (Apunte 13, solo anotaciones) (15 min)
Una **entidad** es una clase Java que se guarda como fila de una tabla. Mirá `entity/Carrera.java`:

| Anotación | Qué hace |
|---|---|
| `@Entity` | Esta clase es una tabla |
| `@Id` + `@GeneratedValue(IDENTITY)` | Clave primaria autoincremental |
| `@ManyToOne` + `@JoinColumn(name="circuito_id")` | Muchas carreras usan un circuito (FK dentro de la misma base) |
| `@Column(nullable=false)` | Columna obligatoria |
| `@Enumerated(EnumType.STRING)` | El enum se guarda como texto (`BORRADOR`), no como número |

- **¿Por qué `STRING` y no el ordinal?** Si se agrega un estado en el medio, los números cambiarían y los datos guardados quedarían mal. Además se lee en la base.
- **Constructor `protected Carrera()` vacío:** JPA lo necesita para crear el objeto al leer de la base. Es `protected` para que nadie lo use por error.
- **Sin setters para todo:** la carrera se modifica con `modificar(...)`, así se controla qué se puede cambiar.
- **Lógica en la entidad:** `Categoria.seSuperponeCon(...)` compara rangos de edad (D22). La regla simple que solo usa datos propios vive en la entidad; la que coordina varias cosas, en el service.

---

## 4. Repositorios de Spring Data (Apunte 16) (15 min)
```java
public interface CarreraRepository extends JpaRepository<Carrera, Long> {
    List<Carrera> findByEstadoOrderByFecha(EstadoCarrera estado);
    List<Carrera> findByEstadoAndFecha(EstadoCarrera estado, LocalDate fecha);
    boolean existsByCircuitoIdAndEstado(Long circuitoId, EstadoCarrera estado);
}
```
- Es una **interfaz sin implementación**. Spring la genera.
- `JpaRepository` ya trae `save`, `findById`, `findAll`, `delete`, `count`.
- **Query methods:** Spring lee el nombre del método y arma el SQL. `findByEstadoAndFecha` = `WHERE estado = ? AND fecha = ?`.
- Debajo está JPA (Hibernate), y debajo JDBC con el pool HikariCP. No los usan directo.

### `@Transactional` y el "dirty checking" (pregunta muy probable)
En `CarreraService.publicar` **no hay `save()`** después de `setEstado(PUBLICADA)`. ¿Cómo se guarda?
- La clase tiene `@Transactional`: todo el método corre en una transacción.
- La carrera la trajo el repositorio, así que JPA la está "vigilando".
- Al terminar el método, JPA ve que cambió y hace el `UPDATE` solo.
- Si en el medio se lanza una excepción, la transacción hace **rollback**: no queda nada a medias.
- `@Transactional(readOnly = true)` en las consultas: avisa que no se modifica nada (más liviano).

---

## 5. DTOs con `record` (10 min)
La API **nunca devuelve entidades**: devuelve DTOs (`CarreraRequest`, `CarreraResponse`).
```java
public record CarreraRequest(
        @NotNull Long circuitoId,
        @NotBlank String nombre,
        @NotNull @FutureOrPresent LocalDate fecha,
        @NotNull @Positive BigDecimal precio,
        @NotNull @Positive Integer tiempoLimiteMin) { }
```
- `record`: clase inmutable de datos en una línea (Java 16+). Constructor, getters, `equals` y `toString` automáticos.
- **Por qué no exponer la entidad:** controlás qué se muestra (no se filtran campos internos), la API no cambia si cambia la tabla, y evitás problemas de serializar relaciones.
- `CarreraResponse.desde(carrera, categorias)` convierte entidad → DTO.

---

## 6. Validación y manejo de errores (Apunte 17) (15 min)
### Validación de formato (Bean Validation)
`@Valid @RequestBody CarreraRequest request` en el controller dispara las anotaciones del record. Si falla, Spring lanza `MethodArgumentNotValidException` **antes** de entrar al service → 400.

### Errores de negocio
El service lanza excepciones de commons. Nunca arma respuestas HTTP:
| Excepción (commons) | HTTP |
|---|---|
| `RecursoNoEncontradoException` | 404 |
| `ConflictoException` | 409 |
| `ReglaDeNegocioException` | 422 |
| `ServicioExternoException` | 502 |
| `ServicioNoDisponibleException` | 503 |

### `GlobalExceptionHandler` (commons)
Un `@RestControllerAdvice` que atrapa esas excepciones y las convierte en `ErrorResponse` con el **mismo formato en todos los servicios**:
```json
{ "timestamp": "...", "status": 422, "codigo": "REGLA_DE_NEGOCIO",
  "mensaje": "La carrera necesita al menos una categoría para publicarse",
  "path": "/api/carreras/5/publicacion", "errores": {} }
```
- El handler de `Exception` es el último recurso: devuelve 500 con mensaje genérico y el detalle va **solo al log** (no se le muestra al cliente información interna).
- **¿Cómo llega a cada servicio sin copiar código?** `CommonsAutoConfiguration` está registrada en `META-INF/spring/...AutoConfiguration.imports`: Spring la activa sola al agregar commons al `pom.xml`.

---

## 7. Configuración (Apunte 17) (5 min)
`application.yml` (perfil local) y `application-docker.yml` (perfil docker).
- `${DB_CARRERAS_USER:carreras}` = toma la variable de entorno; si no existe, usa el valor por defecto.
- En docker, la base se llama por nombre de servicio (`db-carreras:5432`), en local por `localhost:5433`.
- Parámetros de negocio configurables: `osrm.timeout: 5s`, `osrm.distancia-maxima-a-calle-metros: 100`.

---

## 8. Patrón State (para ms-inscripciones, aún no programado) (5 min)
Hoy ms-carreras tiene un enum simple (`EstadoCarrera { BORRADOR, PUBLICADA }`) y el service chequea con `esBorrador()`. En ms-inscripciones el estado será un **enum con comportamiento**:
```java
public enum EstadoInscripcion {
    PENDIENTE_PAGO {
        EstadoInscripcion confirmar(Inscripcion i) { return CONFIRMADA; }
        EstadoInscripcion vencer(Inscripcion i)    { return VENCIDA; }
        EstadoInscripcion cancelar(Inscripcion i)  { return CANCELADA; }
    },
    CONFIRMADA {
        EstadoInscripcion cancelar(Inscripcion i)  { return CANCELADA; } // RN09
    },
    VENCIDA, CANCELADA;

    // Por defecto, cualquier transición es inválida → 409
    EstadoInscripcion confirmar(Inscripcion i) { throw new ConflictoException("No se puede confirmar"); }
    EstadoInscripcion vencer(Inscripcion i)    { throw new ConflictoException("No se puede vencer"); }
    EstadoInscripcion cancelar(Inscripcion i)  { throw new ConflictoException("No se puede cancelar"); }
}
// En la entidad: this.estado = this.estado.confirmar(this);
```
(Esquema ilustrativo; el código real lo escribe el equipo.) Idea clave: **cada estado sabe a dónde puede ir**. El service no tiene `if (estado == ...)`.

---

## Autoevaluación
1. Recorré `POST /api/circuitos` de punta a punta: qué clase, qué método, qué excepciones puede tirar.
2. ¿Por qué `publicar` no llama a `save()` y aun así se guarda?
3. ¿Qué pasa si mando una carrera sin precio? ¿Y con fecha de ayer? ¿Qué código y quién lo decide?
4. ¿Por qué la API devuelve `CarreraResponse` y no `Carrera`?
5. ¿Cómo sabe Spring qué SQL ejecutar para `findByEstadoAndFecha`?
6. ¿Cómo llega el `GlobalExceptionHandler` de commons a ms-carreras?
7. ¿Para qué el `flush()` en `CircuitoService.modificar`?

<details><summary>Respuestas</summary>

1. `CircuitoController.crear` → `CircuitoService.crear`: `validarPuntos` (menos de 2 → 422), `trazar` → `OsrmClient.trazar` (falla/timeout/sin ruta/punto lejos de calle → 502; distancia 0 → 422), `aplicarTrazado` (tipos por orden), `save`. 201 con `Location`.
2. `@Transactional` + dirty checking: la entidad la trajo JPA, al cerrar la transacción detecta el cambio y hace el UPDATE.
3. Sin precio: 400 por `@NotNull` (lo decide Bean Validation antes del service). Fecha de ayer: 400 por `@FutureOrPresent`.
4. Control de lo expuesto, desacople de la tabla, sin problemas de serializar relaciones.
5. Lee el nombre del método (query method) y genera la consulta.
6. Autoconfiguración: `CommonsAutoConfiguration` listada en `AutoConfiguration.imports`; basta con la dependencia en el `pom.xml`.
7. Hibernate inserta antes de borrar; sin el flush, los puntos nuevos chocarían con la restricción única `(circuito_id, orden)` de los viejos.
</details>

---

## Posibles preguntas incómodas sobre ms-carreras
- **`GET /api/carreras/{id}` es público y devuelve carreras en cualquier estado**, también en borrador. Un visitante que adivine el id ve un borrador. Respuesta posible: "es información no sensible y el listado público solo muestra publicadas; si hiciera falta, se filtra por estado". Conviene que el equipo decida si lo dejan así.
- **`ddl-auto: update`**: el esquema lo genera Hibernate. Está bien para el TP; en producción se usaría una herramienta de migraciones (Flyway/Liquibase).

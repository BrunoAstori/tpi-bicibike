package ar.edu.utnfc.backend.resultados.service;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.commons.excepciones.RecursoNoEncontradoException;
import ar.edu.utnfc.backend.resultados.dto.ClasificacionCategoria;
import ar.edu.utnfc.backend.resultados.dto.FilaClasificacion;
import ar.edu.utnfc.backend.resultados.dto.ResultadoPropioResponse;
import ar.edu.utnfc.backend.resultados.entity.Cronometraje;
import ar.edu.utnfc.backend.resultados.entity.EstadoCronometraje;
import ar.edu.utnfc.backend.resultados.entity.EstadoTiempo;
import ar.edu.utnfc.backend.resultados.entity.Participante;
import ar.edu.utnfc.backend.resultados.entity.ResultadoPublicado;
import ar.edu.utnfc.backend.resultados.entity.Tiempo;
import ar.edu.utnfc.backend.resultados.repository.CronometrajeRepository;
import ar.edu.utnfc.backend.resultados.repository.ResultadoPublicadoRepository;
import ar.edu.utnfc.backend.resultados.repository.TiempoRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** F14 clasificación por categoría, F16 publicación y F17 consulta pública. */
@Service
@Transactional
public class ClasificacionService {

    private static final String CLASIFICADO = "CLASIFICADO";
    private static final String DNF = "DNF";

    private final CronometrajeRepository cronometrajeRepository;
    private final TiempoRepository tiempoRepository;
    private final ResultadoPublicadoRepository resultadoRepository;

    public ClasificacionService(CronometrajeRepository cronometrajeRepository, TiempoRepository tiempoRepository,
            ResultadoPublicadoRepository resultadoRepository) {
        this.cronometrajeRepository = cronometrajeRepository;
        this.tiempoRepository = tiempoRepository;
        this.resultadoRepository = resultadoRepository;
    }

    /** F14: clasificación preliminar, calculada en el momento con los tiempos actuales. */
    @Transactional(readOnly = true)
    public List<ClasificacionCategoria> preliminar(Long carreraId) {
        buscarCronometraje(carreraId);
        return clasificar(tiempoRepository.findByParticipanteCarreraIdOrderByParticipanteDorsal(carreraId));
    }

    /** F16, RN19: solo con el cronometraje cerrado y sin tiempos EN_REVISION. Lo publicado ya no se modifica. */
    public List<ClasificacionCategoria> publicar(Long carreraId) {
        Cronometraje cronometraje = buscarCronometraje(carreraId);
        cronometraje.verificarCerrado();   // abierto: falta cerrar; publicado: no se publica dos veces
        if (tiempoRepository.existsByParticipanteCarreraIdAndEstado(carreraId, EstadoTiempo.EN_REVISION)) {
            throw new ConflictoException("Hay tiempos EN_REVISION en la carrera " + carreraId
                    + ": el administrador tiene que validarlos, corregirlos o descartarlos antes de publicar");
        }
        List<Tiempo> tiempos = tiempoRepository.findByParticipanteCarreraIdOrderByParticipanteDorsal(carreraId);
        Map<Long, Participante> porCiclista = tiempos.stream().map(Tiempo::getParticipante)
                .collect(Collectors.toMap(Participante::getCiclistaId, p -> p));
        List<ClasificacionCategoria> clasificacion = clasificar(tiempos);
        for (ClasificacionCategoria categoria : clasificacion) {
            for (FilaClasificacion f : categoria.filas()) {
                resultadoRepository.save(new ResultadoPublicado(carreraId, porCiclista.get(f.ciclistaId()),
                        f.posicion(), f.tiempoTotalSeg(), f.difAnteriorSeg(), f.difPrimeroSeg(), f.condicion()));
            }
        }
        cronometraje.publicar();
        return clasificacion;
    }

    /** F17: resultados oficiales, sin token. 404 si todavía no se publicaron. */
    @Transactional(readOnly = true)
    public List<ClasificacionCategoria> publicados(Long carreraId) {
        if (buscarCronometraje(carreraId).getEstado() != EstadoCronometraje.PUBLICADO) {
            throw new RecursoNoEncontradoException("Los resultados de la carrera " + carreraId
                    + " todavía no se publicaron");
        }
        // Las filas se guardaron en el orden de la clasificación: leerlas por id las devuelve en ese orden.
        Map<Long, List<ResultadoPublicado>> porCategoria = resultadoRepository.findByCarreraIdOrderById(carreraId)
                .stream().collect(Collectors.groupingBy(r -> r.getParticipante().getCategoriaId(), TreeMap::new,
                        Collectors.toList()));
        List<ClasificacionCategoria> resultado = new ArrayList<>();
        porCategoria.forEach((categoriaId, filas) -> {
            resultado.add(new ClasificacionCategoria(categoriaId, filas.getFirst().getParticipante().getCategoriaNombre(),
                    filas.stream().map(ClasificacionService::fila).toList()));
        });
        return resultado;
    }

    @Transactional(readOnly = true)
    public ClasificacionCategoria publicadosDeCategoria(Long carreraId, Long categoriaId) {
        return publicados(carreraId).stream().filter(c -> c.categoriaId().equals(categoriaId)).findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("La categoría " + categoriaId
                        + " no tiene resultados en la carrera " + carreraId));
    }

    /** Resultados publicados del ciclista del token (RN20: solo los propios, por el sub). */
    @Transactional(readOnly = true)
    public List<ResultadoPropioResponse> mios(String keycloakId) {
        return resultadoRepository.findByParticipanteKeycloakIdOrderByCarreraId(keycloakId).stream()
                .map(ResultadoPropioResponse::desde).toList();
    }

    /**
     * RN18: por categoría, los VALIDADOS ordenados por tiempo ascendente; empate = misma posición. Diferencia con el
     * anterior y con el primero. Después los que no tienen tiempo (en revisión o en carrera) y al final los DNF
     * (también los DESCARTADOS). Los DNS no figuran.
     */
    static List<ClasificacionCategoria> clasificar(List<Tiempo> tiempos) {
        Map<Long, List<Tiempo>> porCategoria = tiempos.stream()
                .filter(t -> t.getEstado() != EstadoTiempo.DNS)
                .collect(Collectors.groupingBy(t -> t.getParticipante().getCategoriaId(), TreeMap::new,
                        Collectors.toList()));
        List<ClasificacionCategoria> resultado = new ArrayList<>();
        porCategoria.forEach((categoriaId, deLaCategoria) -> {
            List<FilaClasificacion> filas = new ArrayList<>();
            List<Tiempo> validados = deLaCategoria.stream().filter(t -> t.getEstado() == EstadoTiempo.VALIDADO)
                    .sorted(Comparator.comparing(Tiempo::getTiempoTotalSeg)).toList();
            for (int i = 0; i < validados.size(); i++) {
                long tiempo = validados.get(i).getTiempoTotalSeg();
                long primero = validados.getFirst().getTiempoTotalSeg();
                long anterior = i == 0 ? tiempo : validados.get(i - 1).getTiempoTotalSeg();
                // Empate con el anterior: misma posición. Si no, la posición es su lugar en la lista (1, 1, 3...).
                int posicion = i > 0 && tiempo == anterior ? filas.get(i - 1).posicion() : i + 1;
                filas.add(new FilaClasificacion(posicion, dorsal(validados.get(i)), ciclista(validados.get(i)),
                        nombre(validados.get(i)), tiempo, FilaClasificacion.formato(tiempo), tiempo - anterior,
                        tiempo - primero, CLASIFICADO));
            }
            deLaCategoria.stream().filter(t -> t.getEstado() != EstadoTiempo.VALIDADO)
                    .sorted(Comparator.comparing(ClasificacionService::esDnf).thenComparing(ClasificacionService::dorsal))
                    .forEach(t -> filas.add(new FilaClasificacion(null, dorsal(t), ciclista(t), nombre(t), null, null,
                            null, null, esDnf(t) ? DNF : t.getEstado().name())));
            resultado.add(new ClasificacionCategoria(categoriaId,
                    deLaCategoria.getFirst().getParticipante().getCategoriaNombre(), filas));
        });
        return resultado;
    }

    private static boolean esDnf(Tiempo t) {
        return t.getEstado() == EstadoTiempo.DNF || t.getEstado() == EstadoTiempo.DESCARTADO;
    }

    private static int dorsal(Tiempo t) {
        return t.getParticipante().getDorsal();
    }

    private static Long ciclista(Tiempo t) {
        return t.getParticipante().getCiclistaId();
    }

    private static String nombre(Tiempo t) {
        return t.getParticipante().getNombre();
    }

    private static FilaClasificacion fila(ResultadoPublicado r) {
        Participante p = r.getParticipante();
        return new FilaClasificacion(r.getPosicion(), p.getDorsal(), p.getCiclistaId(), p.getNombre(),
                r.getTiempoTotalSeg(), FilaClasificacion.formato(r.getTiempoTotalSeg()), r.getDifAnteriorSeg(),
                r.getDifPrimeroSeg(), r.getCondicion());
    }

    private Cronometraje buscarCronometraje(Long carreraId) {
        return cronometrajeRepository.findById(carreraId).orElseThrow(() -> new RecursoNoEncontradoException(
                "La carrera " + carreraId + " no tiene cronometraje"));
    }
}

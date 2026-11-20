-- Datos iniciales de ms-resultados (D18; docs/05-datos.md): el cronometraje de la "Carrera UTN FRC" (carrera de hoy) ya abierto,
-- con la copia de los puntos de control (circuito 1 de ms-carreras) y del padrón (inscripciones 1-3 de
-- ms-inscripciones). Así se pueden mandar lecturas en vivo sin depender de los otros servicios.
-- Idempotente: ids fijos con ON CONFLICT. La fecha y la largada se recalculan en cada arranque (hora de Córdoba).
-- Para volver a empezar la demo (borra lecturas y tiempos): docker compose down -v.

INSERT INTO cronometraje (carrera_id, fecha, distancia_km, tiempo_limite_min, estado)
SELECT 1, h.hoy, 5.366, 900, 'ABIERTO'
FROM (SELECT CAST(now() AT TIME ZONE 'America/Argentina/Cordoba' AS date) AS hoy) AS h
ON CONFLICT (carrera_id) DO UPDATE SET fecha = EXCLUDED.fecha;

-- Circuito cerrado: salida y llegada en el mismo punto (RN13).
INSERT INTO punto_control_copia (id, carrera_id, orden, tipo, latitud, longitud) VALUES
    (1, 1, 1, 'SALIDA',     -31.428116, -64.187623),
    (2, 1, 2, 'CHECKPOINT', -31.432679, -64.179404),
    (3, 1, 3, 'CHECKPOINT', -31.424677, -64.176386),
    (4, 1, 4, 'LLEGADA',    -31.428116, -64.187623)
ON CONFLICT (id) DO NOTHING;

-- ciclista1, 2 y 3 = Tano, Franco y Diego (ids de ms-inscripciones; keycloak_id = sub del token, keycloak/realm-export.json), Elite / Sub23 (categoría 103), tanda de las 08:00.
INSERT INTO participante (id, carrera_id, ciclista_id, keycloak_id, inscripcion_id, dorsal, nombre, categoria_id, categoria_nombre,
                          fecha_carrera, largada)
SELECT p.id, 1, p.ciclista_id, p.keycloak_id, p.inscripcion_id, p.dorsal, p.nombre, 103, 'Elite / Sub23', h.hoy,
       (h.hoy + TIME '08:00') AT TIME ZONE 'America/Argentina/Cordoba'
FROM (VALUES
        (1, 1, '11111111-1111-1111-1111-111111111111', 1, 1, 'Tano Martinoli'),
        (2, 2, '22222222-2222-2222-2222-222222222222', 2, 2, 'Franco Pesci'),
        (3, 3, '33333333-3333-3333-3333-333333333333', 3, 3, 'Diego Serrano')
     ) AS p(id, ciclista_id, keycloak_id, inscripcion_id, dorsal, nombre),
     (SELECT CAST(now() AT TIME ZONE 'America/Argentina/Cordoba' AS date) AS hoy) AS h
ON CONFLICT (id) DO UPDATE SET fecha_carrera = EXCLUDED.fecha_carrera, largada = EXCLUDED.largada,
                               keycloak_id = EXCLUDED.keycloak_id;

SELECT setval(pg_get_serial_sequence('punto_control_copia', 'id'), (SELECT MAX(id) FROM punto_control_copia));
SELECT setval(pg_get_serial_sequence('participante', 'id'), (SELECT MAX(id) FROM participante));

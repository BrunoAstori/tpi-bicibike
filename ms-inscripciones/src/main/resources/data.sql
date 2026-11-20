-- Datos iniciales de ms-inscripciones (D18; docs/05-datos.md).
-- Se ejecuta en cada arranque, después de que Hibernate crea las tablas. Es idempotente:
-- ids fijos con ON CONFLICT. Las fechas se recalculan siempre respecto de hoy, igual que en ms-carreras.

-- Una sola inscripción activa por ciclista y carrera (RN03) y dorsal único por carrera (RN05).
-- Índices únicos parciales: solo cuentan los estados activos, así una VENCIDA o CANCELADA libera el lugar y el dorsal.
CREATE UNIQUE INDEX IF NOT EXISTS ux_inscripcion_activa_ciclista ON inscripcion (carrera_id, ciclista_id)
    WHERE estado IN ('PENDIENTE_PAGO', 'CONFIRMADA');
CREATE UNIQUE INDEX IF NOT EXISTS ux_inscripcion_activa_dorsal ON inscripcion (carrera_id, dorsal)
    WHERE estado IN ('PENDIENTE_PAGO', 'CONFIRMADA');

-- keycloak_id = id fijo del usuario en keycloak/realm-export.json (es el "sub" del token).
-- Los tres son varones de 19 a 29 años al 31/12: categoría Elite / Sub23 (docs/05, comprobaciones C5 y C6).
INSERT INTO ciclista (id, keycloak_id, documento, nombre, apellido, fecha_nacimiento, genero, email) VALUES
    (1, '11111111-1111-1111-1111-111111111111', '40111111', 'Tano',   'Martinoli', '2000-03-15', 'M', 'ciclista1@carreras.test'),
    (2, '22222222-2222-2222-2222-222222222222', '40222222', 'Franco', 'Pesci',     '1999-07-02', 'M', 'ciclista2@carreras.test'),
    (3, '33333333-3333-3333-3333-333333333333', '40333333', 'Diego',  'Serrano',   '2001-11-20', 'M', 'ciclista3@carreras.test')
ON CONFLICT (id) DO NOTHING;

-- Carreras e ids de categoría de ms-carreras/data.sql (Elite / Sub23 = 103 en la carrera 1 y 203 en la 2).
-- 1-3: CONFIRMADAS en la "Carrera UTN FRC", la carrera de hoy (D18), para el cronometraje en vivo.
-- 4:   PENDIENTE_PAGO con el plazo vencido: la tarea programada la pasa a VENCIDA al arrancar (RN06).
-- 5:   CONFIRMADA en la carrera en dos días: al cancelarla no hay reembolso (faltan menos de 72 h, RN09).
-- La largada se arma con la fecha y la hora de la tanda en hora de Córdoba (PostgreSQL corre en UTC).
INSERT INTO inscripcion (id, ciclista_id, carrera_id, categoria_id, categoria_nombre, fecha_carrera, largada, precio,
                         dorsal, estado, fecha_inscripcion, vence_en)
SELECT i.id, i.ciclista_id, i.carrera_id, i.categoria_id, 'Elite / Sub23', h.hoy + i.dias,
       (h.hoy + i.dias + i.hora) AT TIME ZONE 'America/Argentina/Cordoba', 15000.00,
       i.dorsal, i.estado, now() - INTERVAL '5 days', now() - INTERVAL '3 days'
FROM (VALUES
        (1, 1, 1, 103, 0, TIME '08:00', 1, 'CONFIRMADA'),
        (2, 2, 1, 103, 0, TIME '08:00', 2, 'CONFIRMADA'),
        (3, 3, 1, 103, 0, TIME '08:00', 3, 'CONFIRMADA'),
        (4, 2, 2, 203, 2, TIME '09:00', 2, 'PENDIENTE_PAGO'),
        (5, 3, 2, 203, 2, TIME '09:00', 3, 'CONFIRMADA')
     ) AS i(id, ciclista_id, carrera_id, categoria_id, dias, hora, dorsal, estado),
     (SELECT CAST(now() AT TIME ZONE 'America/Argentina/Cordoba' AS date) AS hoy) AS h
ON CONFLICT (id) DO UPDATE SET fecha_carrera = EXCLUDED.fecha_carrera, largada = EXCLUDED.largada;

-- Con ids fijos las secuencias no avanzan: se ubican en el máximo para que lo que se cree después no choque.
SELECT setval(pg_get_serial_sequence('ciclista', 'id'), (SELECT MAX(id) FROM ciclista));
SELECT setval(pg_get_serial_sequence('inscripcion', 'id'), (SELECT MAX(id) FROM inscripcion));

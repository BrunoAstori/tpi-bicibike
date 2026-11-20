-- Datos iniciales de ms-carreras (D18, D21; docs/05-datos.md).
-- Se ejecuta en cada arranque, después de que Hibernate crea las tablas. Es idempotente:
-- ids fijos con ON CONFLICT. Las fechas de las carreras se recalculan siempre respecto de hoy.

-- Circuito cerrado "Ciudad Universitaria" (los puntos están en el Parque Sarmiento, al lado de CU, Córdoba): salida y llegada en el mismo punto (RN13).
-- Distancia y trazado obtenidos de OSRM con estos mismos puntos (el seed no puede llamar a OSRM).
INSERT INTO circuito (id, nombre, distancia_km, trazado, fecha_trazado)
VALUES (1, 'Ciudad Universitaria', 5.366, 'vhy~DrswfKiA]pAgGZwAHKHKBCFEHIL?L?LCHCHCHGBCBCJKDIDIDKBK@M@K@MAG?MCMCMEKIOCCACCC?KAU?G?IAK?S?M@MB]?MBY@YBUBQDUDYDUFSH[HSLUXc@\q@r@sAJSP]HQBCBCJBt@n@TPRJNDFBTDPBB?L?PCJC\GXI`@MNK^WRUT]P[Xq@Nc@Ni@Je@DUVkBDWDe@De@Bg@@oA?u@Ae@EaAAaA@w@Bm@Jw@F_@Pu@Ru@JUXi@DMDIRe@Tc@Vc@b@{@\u@L[HYFa@D_@Bc@?[A]CWGe@I]GUISMWMQSWSSOKSMMGg@Ow@Og@Gi@Em@Ae@@UBQ@AEACEQ?KDa@RwBFw@DSFQFKPSHEDG@GBE@G?GAECGEGGEIEMAMAM?O?K@MBIBGBKFCBCBa@HE@K@}BFM?OAIAOCMEICKAK?k@BM?KAq@Ey@Gc@CA?cAIEAsAOw@Ie@GUCW?O?M@WBQ@ODQD_@Ni@TA?YLoAn@mAh@}@^aBn@i@TYLWPWP]VWXuD|DOJKDKBQBICGAI?G@G@GBEBGDCFEFCHCJ?H?H?F@HBHBFBFFFFDHBF@H@FFDFFJHR\dAHRFLLRPTl@t@HLJLNRLRJPb@hAj@bBnAjDz@`Ch@|AJZ~ArE^rAJZlBnFHTXx@N^Tl@lAbDL`@N\p@lBfAbDLb@HTBHBLBN?H?B?LAJABGJEJENCLAL?N@N?@@H?@DL@FBFBDDHFHHFHFJFJBLBL?L?LCHDBBBBBBDDFJBFBJxAtDoAhGmDiA', now())
ON CONFLICT (id) DO NOTHING;

INSERT INTO punto_control (id, circuito_id, orden, tipo, latitud, longitud) VALUES
    (1, 1, 1, 'SALIDA',     -31.428116, -64.187623),
    (2, 1, 2, 'CHECKPOINT', -31.432679, -64.179404),
    (3, 1, 3, 'CHECKPOINT', -31.424677, -64.176386),
    (4, 1, 4, 'LLEGADA',    -31.428116, -64.187623)
ON CONFLICT (id) DO NOTHING;

-- 1: "Carrera UTN FRC", la carrera de hoy (D18), para probar el cronometraje en vivo. Tiempo límite largo (hasta las 23 h)
--    para que el cronometraje no se cierre solo antes de la demo.
-- 2: carrera en dos días, para cancelar una inscripción confirmada sin reembolso (faltan menos de 72 h, RN09).
-- 3: carrera futura con inscripciones abiertas.
-- La fecha se toma en hora de Córdoba: PostgreSQL corre en UTC y desde las 21 h CURRENT_DATE ya sería mañana.
INSERT INTO carrera (id, circuito_id, nombre, fecha, precio, tiempo_limite_min, estado)
SELECT c.id, 1, c.nombre, h.hoy + c.dias, c.precio, c.limite, 'PUBLICADA'
FROM (VALUES
        (1, 'Carrera UTN FRC',     0, 15000.00, 900),
        (2, 'Carrera en dos días', 2, 15000.00, 180),
        (3, 'Gran Fondo Córdoba', 30, 25000.00, 240)
     ) AS c(id, nombre, dias, precio, limite),
     (SELECT CAST(now() AT TIME ZONE 'America/Argentina/Cordoba' AS date) AS hoy) AS h
ON CONFLICT (id) DO UPDATE SET fecha = EXCLUDED.fecha;

-- Las carreras 1 y 2 largan en una sola tanda; la 3 en dos: varones (tanda 3) y damas (tanda 4).
INSERT INTO tanda (id, carrera_id, numero, hora_largada) VALUES
    (1, 1, 1, '08:00'),
    (2, 2, 1, '09:00'),
    (3, 3, 1, '09:00'),
    (4, 3, 2, '09:05')
ON CONFLICT (id) DO NOTHING;

-- Categorías de la tabla D21 (docs/00-decisiones.md) en las tres carreras. Edad máxima 99 = sin tope.
-- Id de la categoría = id de la carrera * 100 + número de fila (101..113, 201..213, 301..313).
INSERT INTO categoria (id, carrera_id, tanda_id, nombre, genero, edad_min, edad_max, dorsal_desde, dorsal_hasta)
SELECT c.carrera_id * 100 + d.n, c.carrera_id,
       CASE d.genero WHEN 'M' THEN c.tanda_varones ELSE c.tanda_damas END,
       d.nombre, d.genero, d.edad_min, d.edad_max, d.desde, d.hasta
FROM (VALUES
        ( 1, 'Cadetes',         'M', 15, 16,  600,  649),
        ( 2, 'Junior',          'M', 17, 18,  500,  549),
        ( 3, 'Elite / Sub23',   'M', 19, 29,    1,   99),
        ( 4, 'Master A1',       'M', 30, 34,  100,  149),
        ( 5, 'Master A2',       'M', 35, 39,  200,  249),
        ( 6, 'Master B1',       'M', 40, 44,  300,  349),
        ( 7, 'Master B2',       'M', 45, 49,  350,  399),
        ( 8, 'Master C1',       'M', 50, 54,  400,  449),
        ( 9, 'Master C2',       'M', 55, 59,  450,  499),
        (10, 'Master D',        'M', 60, 99,  900,  949),
        (11, 'Damas Elite',     'F', 15, 34, 1000, 1029),
        (12, 'Damas Master A',  'F', 35, 44, 1030, 1049),
        (13, 'Damas Master B',  'F', 45, 99, 1050, 1069)
     ) AS d(n, nombre, genero, edad_min, edad_max, desde, hasta),
     (VALUES (1, 1, 1), (2, 2, 2), (3, 3, 4)) AS c(carrera_id, tanda_varones, tanda_damas)
ON CONFLICT (id) DO NOTHING;

-- Con ids fijos las secuencias no avanzan: se ubican en el máximo para que lo que se cree después no choque.
SELECT setval(pg_get_serial_sequence('circuito', 'id'), (SELECT MAX(id) FROM circuito));
SELECT setval(pg_get_serial_sequence('punto_control', 'id'), (SELECT MAX(id) FROM punto_control));
SELECT setval(pg_get_serial_sequence('carrera', 'id'), (SELECT MAX(id) FROM carrera));
SELECT setval(pg_get_serial_sequence('tanda', 'id'), (SELECT MAX(id) FROM tanda));
SELECT setval(pg_get_serial_sequence('categoria', 'id'), (SELECT MAX(id) FROM categoria));

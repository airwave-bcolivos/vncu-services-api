BEGIN;

INSERT INTO specialties (code, name, name_key) VALUES
    ('GASFITERO', 'Gasfitero', 'gasfitero'),
    ('ELECTRICISTA', 'Electricista', 'electricista'),
    ('PINTURA', 'Pintura', 'pintura'),
    ('MAESTRO_DE_OBRAS', 'Maestro de Obras', 'maestro de obras'),
    ('TECNICO_ELECTRODOMESTICOS', 'Técnico de Electrodomésticos', 'técnico de electrodomésticos'),
    ('LIMPIEZA', 'Limpieza', 'limpieza')
ON CONFLICT (code) DO NOTHING;

-- Convierte códigos y nombres históricos al código estable que usa el catálogo.
UPDATE technician_profiles p
SET specialty = s.code
FROM specialties s
WHERE p.specialty <> s.code
  AND LOWER(TRANSLATE(TRIM(REGEXP_REPLACE(p.specialty, '[[:space:]]+', ' ', 'g')),
                      'ÁÉÍÓÚÜÑ', 'áéíóúüñ')) IN (LOWER(s.code), s.name_key);

UPDATE job_offers j
SET specialty = s.code
FROM specialties s
WHERE j.specialty <> s.code
  AND LOWER(TRANSLATE(TRIM(REGEXP_REPLACE(j.specialty, '[[:space:]]+', ' ', 'g')),
                      'ÁÉÍÓÚÜÑ', 'áéíóúüñ')) IN (LOWER(s.code), s.name_key);

COMMIT;

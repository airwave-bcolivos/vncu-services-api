-- Ejecuta este INSERT desde tu cliente PostgreSQL. Requiere pgcrypto.
-- Reemplaza los dos NULL por el correo y la contraseña, entre comillas simples.
-- Usa una copia de la sentencia y evita guardar la contraseña en el repositorio.
INSERT INTO users (email, password, role, is_active)
VALUES (
    NULL,                          -- Correo
    crypt(NULL, gen_salt('bf', 10)), -- Contraseña
    'ADMIN',
    TRUE
)
RETURNING id, email, role;

-- Login moves from phone OTP to email / Google: phone becomes optional
ALTER TABLE users ALTER COLUMN phone DROP NOT NULL;

ALTER TABLE users ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'USER';
ALTER TABLE users ADD COLUMN totp_secret VARCHAR(64);
ALTER TABLE users ADD COLUMN totp_enabled BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE users ADD COLUMN totp_recovery_codes TEXT;

UPDATE users SET role = 'ADMIN' WHERE email = 'admin@revente.com';
UPDATE users SET username = 'juanperez' WHERE email = 'juan.perez@example.com';

-- More demo data so the catalog has something to browse
INSERT INTO events (id, created_at, updated_at, title, description, location, event_date, category, status, image_url)
VALUES
('88888888-8888-8888-8888-888888888888', NOW(), NOW(), 'Festival Vivo x el Rock', 'Dos días de rock peruano e internacional.', 'Explanada Costa Verde, San Miguel', NOW() + INTERVAL '60 days', 'CONCERT', 'ACTIVE', 'https://example.com/vivoxelrock.jpg'),
('99999999-9999-9999-9999-999999999999', NOW(), NOW(), 'Perú vs Brasil - Eliminatorias', 'Fecha clave rumbo al Mundial.', 'Estadio Nacional, Lima', NOW() + INTERVAL '20 days', 'SPORTS', 'ACTIVE', 'https://example.com/peru-brasil.jpg');

INSERT INTO tickets (id, created_at, updated_at, event_id, seller_id, section, row_seat, original_price, listing_price, quantity, status, version)
VALUES
('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', NOW(), NOW(), '33333333-3333-3333-3333-333333333333', '22222222-2222-2222-2222-222222222222', 'Campo B', 'General', 380.00, 350.00, 1, 'AVAILABLE', 0),
('bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb', NOW(), NOW(), '99999999-9999-9999-9999-999999999999', '22222222-2222-2222-2222-222222222222', 'Oriente', 'Fila 12 Asiento 8', 180.00, 220.00, 2, 'AVAILABLE', 0),
('cccccccc-cccc-cccc-cccc-cccccccccccc', NOW(), NOW(), '88888888-8888-8888-8888-888888888888', '22222222-2222-2222-2222-222222222222', 'VIP', 'General', 450.00, 400.00, 1, 'AVAILABLE', 0);

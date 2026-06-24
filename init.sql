-- DB Schema init for THE 90 - Smart Ordering System

-- Create Enums if they do not exist
DO $$ 
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'user_role') THEN
        CREATE TYPE user_role AS ENUM ('ADMIN', 'STAFF', 'KITCHEN');
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'table_status') THEN
        CREATE TYPE table_status AS ENUM ('EMPTY', 'OCCUPIED', 'WAITING_PAYMENT');
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'session_status') THEN
        CREATE TYPE session_status AS ENUM ('ACTIVE', 'WAITING_PAYMENT', 'CLOSED', 'EXPIRED');
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'order_status') THEN
        CREATE TYPE order_status AS ENUM ('PENDING', 'PAID', 'CANCELLED');
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'item_status') THEN
        CREATE TYPE item_status AS ENUM ('PENDING', 'COOKING', 'SERVED', 'CANCELLED');
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'webhook_status') THEN
        CREATE TYPE webhook_status AS ENUM ('PROCESSED', 'DUPLICATED', 'AMOUNT_MISMATCH', 'FAILED');
    END IF;
END $$;

-- Drop tables if they exist (for a clean setup)
DROP TABLE IF EXISTS webhook_logs CASCADE;
DROP TABLE IF EXISTS order_details CASCADE;
DROP TABLE IF EXISTS orders CASCADE;
DROP TABLE IF EXISTS products CASCADE;
DROP TABLE IF EXISTS categories CASCADE;
DROP TABLE IF EXISTS table_sessions CASCADE;
DROP TABLE IF EXISTS restaurant_tables CASCADE;
DROP TABLE IF EXISTS users CASCADE;

-- Create Tables
CREATE TABLE users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  username VARCHAR(50) UNIQUE NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  role user_role NOT NULL,
  full_name VARCHAR(100),
  is_active BOOLEAN DEFAULT true,
  created_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE restaurant_tables (
  id SERIAL PRIMARY KEY,
  table_number VARCHAR(10) UNIQUE NOT NULL,
  status table_status NOT NULL DEFAULT 'EMPTY',
  qr_token VARCHAR(64) UNIQUE NOT NULL,
  capacity INT DEFAULT 4,
  position_x INT DEFAULT 0,
  position_y INT DEFAULT 0
);

CREATE TABLE table_sessions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  table_id INT REFERENCES restaurant_tables(id),
  session_token VARCHAR(64) UNIQUE NOT NULL,
  status session_status NOT NULL DEFAULT 'ACTIVE',
  opened_at TIMESTAMPTZ DEFAULT NOW(),
  closed_at TIMESTAMPTZ,
  expires_at TIMESTAMPTZ NOT NULL,
  guest_count INT DEFAULT 1
);

CREATE TABLE categories (
  id SERIAL PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  display_order INT DEFAULT 0,
  is_active BOOLEAN DEFAULT true
);

CREATE TABLE products (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name VARCHAR(150) NOT NULL,
  category_id INT REFERENCES categories(id),
  price BIGINT NOT NULL,
  image_url TEXT,
  topping_options JSONB,
  is_available BOOLEAN DEFAULT true,
  display_order INT DEFAULT 0,
  description TEXT
);

CREATE TABLE orders (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  session_id UUID REFERENCES table_sessions(id),
  total_amount BIGINT NOT NULL DEFAULT 0,
  status order_status NOT NULL DEFAULT 'PENDING',
  payment_method VARCHAR(30),
  note TEXT,
  created_at TIMESTAMPTZ DEFAULT NOW(),
  paid_at TIMESTAMPTZ
);

CREATE TABLE order_details (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  order_id UUID REFERENCES orders(id),
  product_id UUID REFERENCES products(id),
  quantity INT NOT NULL DEFAULT 1,
  unit_price BIGINT NOT NULL,
  toppings JSONB,
  status item_status NOT NULL DEFAULT 'PENDING',
  note TEXT
);

CREATE TABLE webhook_logs (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  event_id VARCHAR(100) UNIQUE NOT NULL,
  order_id UUID REFERENCES orders(id),
  amount BIGINT NOT NULL,
  status webhook_status NOT NULL,
  raw_payload JSONB,
  received_at TIMESTAMPTZ DEFAULT NOW()
);

-- Indexing for performance
CREATE INDEX idx_session_token ON table_sessions(session_token);
CREATE INDEX idx_table_qr ON restaurant_tables(qr_token);
CREATE INDEX idx_order_session ON orders(session_id);
CREATE INDEX idx_webhook_event ON webhook_logs(event_id);

-- Default Admin User (Password is 'admin123' hashed with BCrypt)
INSERT INTO users (username, password_hash, role, full_name, is_active)
VALUES ('admin', '$2a$10$P2N5Z/7Zt89eXqS5M1aO1.i.9c59lqE5Hh22bF6.8jQ11wO4n.O8e', 'ADMIN', 'Administrator', true);

-- Default Kitchen & Staff Users (Password is 'staff123' hashed with BCrypt)
INSERT INTO users (username, password_hash, role, full_name, is_active)
VALUES 
('kitchen1', '$2a$10$UuqT89vQ8FwBq6.M6j6k1uC10X/ZgK/V/8k9a5oFhM.zNf27UqPHe', 'KITCHEN', 'Kitchen User 1', true),
('staff1', '$2a$10$UuqT89vQ8FwBq6.M6j6k1uC10X/ZgK/V/8k9a5oFhM.zNf27UqPHe', 'STAFF', 'Staff User 1', true);

-- Mock Restaurant Tables
INSERT INTO restaurant_tables (table_number, qr_token, capacity, position_x, position_y)
VALUES 
('T1', 'table1_token', 4, 100, 100),
('T2', 'table2_token', 4, 250, 100),
('T3', 'table3_token', 2, 400, 100),
('T4', 'table4_token', 6, 100, 250),
('T5', 'table5_token', 8, 250, 250);

-- Mock Categories
INSERT INTO categories (name, display_order, is_active)
VALUES 
('Trà Sữa & Trà Trái Cây', 1, true),
('Ăn Vặt', 2, true),
('Cà Phê', 3, true),
('Topping', 4, true);

-- Mock Products
-- Category 1: Trà Sữa & Trà Trái Cây
INSERT INTO products (name, category_id, price, image_url, topping_options, is_available, display_order, description)
VALUES 
('Trà Sữa Trân Châu Hoàng Gia', 1, 45000, 'https://res.cloudinary.com/demo/image/upload/v1620000000/milk_tea.jpg', '[{"name": "Trân châu đen", "price": 5000}, {"name": "Thạch nha đam", "price": 7000}]'::jsonb, true, 1, 'Trà sữa thơm béo kết hợp trân châu dai giòn sần sật.'),
('Trà Đào Hồng Đài', 1, 39000, 'https://res.cloudinary.com/demo/image/upload/v1620000000/peach_tea.jpg', '[{"name": "Thạch đào", "price": 5000}]'::jsonb, true, 2, 'Trà đào thanh mát với miếng đào ngâm giòn ngọt.');

-- Category 2: Ăn Vặt
INSERT INTO products (name, category_id, price, image_url, topping_options, is_available, display_order, description)
VALUES 
('Bánh Tráng Trộn Tây Ninh', 2, 25000, 'https://res.cloudinary.com/demo/image/upload/v1620000000/banh_trang.jpg', '[]'::jsonb, true, 1, 'Bánh tráng thơm cay với khô bò, trứng cút, xoài xanh và hành phi.'),
('Khoai Tây Chiên Bơ Tỏi', 2, 35000, 'https://res.cloudinary.com/demo/image/upload/v1620000000/fries.jpg', '[]'::jsonb, true, 2, 'Khoai tây chiên giòn rụm tẩm sốt bơ tỏi thơm lừng.');

-- Category 3: Cà Phê
INSERT INTO products (name, category_id, price, image_url, topping_options, is_available, display_order, description)
VALUES 
('Cà Phê Sữa Đá Sài Gòn', 3, 29000, 'https://res.cloudinary.com/demo/image/upload/v1620000000/coffee.jpg', '[]'::jsonb, true, 1, 'Cà phê rang xay nguyên chất pha sữa đặc truyền thống.');

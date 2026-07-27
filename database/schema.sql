-- =====================================================
-- AutoLink Database Schema (Reference)
-- NOTE: Spring Boot (spring.jpa.hibernate.ddl-auto=update)
-- will auto-create these tables when the backend starts.
-- This file is for reference / manual setup if needed.
-- =====================================================

CREATE DATABASE IF NOT EXISTS autolink_db;
USE autolink_db;

-- Passengers
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    phone VARCHAR(15) NOT NULL UNIQUE,
    created_at DATETIME NOT NULL
);

-- Drivers
CREATE TABLE IF NOT EXISTS drivers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    phone VARCHAR(15) NOT NULL UNIQUE,
    vehicle_number VARCHAR(20) NOT NULL,
    route_name VARCHAR(255),
    route_origin VARCHAR(255),
    route_destination VARCHAR(255),
    origin_lat DOUBLE,
    origin_lng DOUBLE,
    dest_lat DOUBLE,
    dest_lng DOUBLE,
    photo_url VARCHAR(255),
    total_seats INT DEFAULT 4,
    available_seats INT DEFAULT 4,
    current_lat DOUBLE,
    current_lng DOUBLE,
    route_active BOOLEAN DEFAULT FALSE,
    -- Index (matches route_stops.seq_index) of the furthest stop this
    -- driver has reached along their route, derived from live GPS.
    -- Drives matching rule "driver hasn't already passed the pickup village".
    current_stop_index INT DEFAULT 0,
    rating_sum BIGINT DEFAULT 0,
    rating_count INT DEFAULT 0,
    created_at DATETIME NOT NULL,
    last_updated DATETIME
);

-- Ordered villages/stops on each driver's route, e.g. for
-- "Kadapa -> Village A -> Village B -> Village C -> Pulivendula":
--   (seq_index=0, village_name='Kadapa'), (seq_index=1, village_name='Village A'), ...
-- Real route-based matching requires both a passenger's pickup and
-- destination to be stops here, in increasing seq_index order.
CREATE TABLE IF NOT EXISTS route_stops (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    driver_id BIGINT NOT NULL,
    seq_index INT NOT NULL,
    village_name VARCHAR(255) NOT NULL,
    lat DOUBLE,
    lng DOUBLE,
    FOREIGN KEY (driver_id) REFERENCES drivers(id) ON DELETE CASCADE
);

-- Real-time waiting requests (the core of AutoLink - no booking, just live signals)
CREATE TABLE IF NOT EXISTS waiting_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    pickup_landmark VARCHAR(255) NOT NULL,
    pickup_lat DOUBLE,
    pickup_lng DOUBLE,
    route_name VARCHAR(255) NOT NULL,
    destination VARCHAR(255) NOT NULL,
    dest_lat DOUBLE,
    dest_lng DOUBLE,
    passenger_count INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'WAITING', -- WAITING, BOARDED, CANCELLED
    boarded_driver_id BIGINT,
    created_at DATETIME NOT NULL,
    boarded_at DATETIME,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (boarded_driver_id) REFERENCES drivers(id) ON DELETE SET NULL
);

-- Trip history (for admin reports)
CREATE TABLE IF NOT EXISTS trips (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    driver_id BIGINT NOT NULL,
    start_time DATETIME,
    end_time DATETIME,
    passengers_carried INT DEFAULT 0,
    status VARCHAR(20) DEFAULT 'ACTIVE', -- ACTIVE, COMPLETED
    FOREIGN KEY (driver_id) REFERENCES drivers(id) ON DELETE CASCADE
);

-- Sample data for quick testing
INSERT INTO users (name, phone, created_at) VALUES
('Test Passenger', '9999999999', NOW());

INSERT INTO drivers (name, phone, vehicle_number, route_name, total_seats, available_seats, current_lat, current_lng, route_active, current_stop_index, created_at, last_updated) VALUES
('Test Driver', '8888888888', 'TS09AB1234', 'Bus Stand → Temple → Market → College', 4, 4, 17.4948, 78.3996, TRUE, 0, NOW(), NOW());

INSERT INTO route_stops (driver_id, seq_index, village_name) VALUES
((SELECT id FROM drivers WHERE phone = '8888888888'), 0, 'Bus Stand'),
((SELECT id FROM drivers WHERE phone = '8888888888'), 1, 'Temple'),
((SELECT id FROM drivers WHERE phone = '8888888888'), 2, 'Market'),
((SELECT id FROM drivers WHERE phone = '8888888888'), 3, 'College');

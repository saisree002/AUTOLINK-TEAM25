-- AutoLink DB schema for H2 (copied from project database/schema.sql)
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    phone VARCHAR(15) NOT NULL UNIQUE,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS drivers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    phone VARCHAR(15) NOT NULL UNIQUE,
    vehicle_number VARCHAR(20) NOT NULL,
    route_name VARCHAR(255),
    photo_url VARCHAR(255),
    total_seats INT DEFAULT 4,
    available_seats INT DEFAULT 4,
    current_lat DOUBLE,
    current_lng DOUBLE,
    route_active BOOLEAN DEFAULT FALSE,
    current_stop_index INT DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    last_updated TIMESTAMP
);

-- Ordered villages/stops on each driver's route (e.g. Kadapa -> Village A ->
-- Village B -> Village C -> Pulivendula). This is what real route-based
-- matching (pickup/destination must both be stops, in order) is built on.
CREATE TABLE IF NOT EXISTS route_stops (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    driver_id BIGINT NOT NULL,
    seq_index INT NOT NULL,
    village_name VARCHAR(255) NOT NULL,
    lat DOUBLE,
    lng DOUBLE,
    FOREIGN KEY (driver_id) REFERENCES drivers(id) ON DELETE CASCADE
);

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
    status VARCHAR(20) NOT NULL DEFAULT 'WAITING',
    boarded_driver_id BIGINT,
    created_at TIMESTAMP NOT NULL,
    boarded_at TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (boarded_driver_id) REFERENCES drivers(id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS trips (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    driver_id BIGINT NOT NULL,
    start_time TIMESTAMP,
    end_time TIMESTAMP,
    passengers_carried INT DEFAULT 0,
    status VARCHAR(20) DEFAULT 'ACTIVE',
    FOREIGN KEY (driver_id) REFERENCES drivers(id) ON DELETE CASCADE
);

-- sample data
INSERT INTO users (name, phone, created_at) VALUES
('Test Passenger', '9999999999', CURRENT_TIMESTAMP());

INSERT INTO drivers (name, phone, vehicle_number, route_name, total_seats, available_seats, current_lat, current_lng, route_active, current_stop_index, created_at, last_updated) VALUES
('Test Driver', '8888888888', 'TS09AB1234', 'Bus Stand → Temple → Market → College', 4, 4, 17.4948, 78.3996, TRUE, 0, CURRENT_TIMESTAMP(), CURRENT_TIMESTAMP());

INSERT INTO route_stops (driver_id, seq_index, village_name) VALUES
((SELECT id FROM drivers WHERE phone = '8888888888'), 0, 'Bus Stand'),
((SELECT id FROM drivers WHERE phone = '8888888888'), 1, 'Temple'),
((SELECT id FROM drivers WHERE phone = '8888888888'), 2, 'Market'),
((SELECT id FROM drivers WHERE phone = '8888888888'), 3, 'College');

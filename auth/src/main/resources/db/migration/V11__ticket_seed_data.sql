-- V11__ticket_seed_data.sql
-- Seed data for ticket booking system (development/testing)

-- Insert sample venues
INSERT INTO venues (id, name, address, city, state, country, zip_code, capacity, image_url) VALUES
    ('a0000000-0000-0000-0000-000000000001', 'Madison Square Garden', '4 Pennsylvania Plaza', 'New York', 'NY', 'US', '10001', 20000, 'https://images.unsplash.com/photo-1459749411175-04bf5292ceea?w=800'),
    ('a0000000-0000-0000-0000-000000000002', 'Staples Center', '1111 S Figueroa St', 'Los Angeles', 'CA', 'US', '90015', 19068, 'https://images.unsplash.com/photo-1540039155733-5bb30b53aa14?w=800'),
    ('a0000000-0000-0000-0000-000000000003', 'Wembley Stadium', 'London HA9 0WS', 'London', NULL, 'UK', 'HA9 0WS', 90000, 'https://images.unsplash.com/photo-1522158637959-30385a09e0da?w=800'),
    ('a0000000-0000-0000-0000-000000000004', 'The O2 Arena', 'Peninsula Square', 'London', NULL, 'UK', 'SE10 0DX', 20000, 'https://images.unsplash.com/photo-1493225457124-a3eb161ffa5f?w=800'),
    ('a0000000-0000-0000-0000-000000000005', 'Red Rocks Amphitheatre', '18300 W Alameda Pkwy', 'Morrison', 'CO', 'US', '80465', 9525, 'https://images.unsplash.com/photo-1470229722913-7c0e2dbbafd3?w=800')
ON CONFLICT DO NOTHING;

-- Insert sample events
INSERT INTO events (id, name, description, venue_id, artist_name, category, event_date, doors_open_at, status, cover_image_url, total_tickets, available_tickets, on_sale_at, max_tickets_per_user, queue_enabled) VALUES
    ('b0000000-0000-0000-0000-000000000001', 'Taylor Swift - The Eras Tour 2026', 'Experience the magic of Taylor Swift live in concert! The Eras Tour returns with new surprises and all your favorite songs spanning her legendary career.', 'a0000000-0000-0000-0000-000000000001', 'Taylor Swift', 'CONCERT', '2026-06-15 20:00:00+00', '2026-06-15 18:00:00+00', 'ON_SALE', 'https://images.unsplash.com/photo-1501281668745-f7f57925c3b4?w=800', 20000, 18500, '2026-02-01 10:00:00+00', 4, true),
    ('b0000000-0000-0000-0000-000000000002', 'Coldplay - Music of the Spheres', 'Coldplay brings their spectacular world tour to Los Angeles with an unforgettable night of music, lights, and sustainable concert technology.', 'a0000000-0000-0000-0000-000000000002', 'Coldplay', 'CONCERT', '2026-07-20 19:30:00+00', '2026-07-20 17:30:00+00', 'ON_SALE', 'https://images.unsplash.com/photo-1429962714451-bb934ecdc4ec?w=800', 19000, 15000, '2026-02-15 10:00:00+00', 6, true),
    ('b0000000-0000-0000-0000-000000000003', 'Ed Sheeran - Mathematics Tour', 'Ed Sheeran performs his greatest hits in an intimate setting at the legendary Red Rocks Amphitheatre.', 'a0000000-0000-0000-0000-000000000005', 'Ed Sheeran', 'CONCERT', '2026-08-10 19:00:00+00', '2026-08-10 17:00:00+00', 'PUBLISHED', 'https://images.unsplash.com/photo-1470229722913-7c0e2dbbafd3?w=800', 9525, 9525, '2026-03-01 10:00:00+00', 4, false),
    ('b0000000-0000-0000-0000-000000000004', 'NBA Finals 2026 - Game 1', 'The NBA Finals tip off at Madison Square Garden. Witness basketball history live!', 'a0000000-0000-0000-0000-000000000001', NULL, 'SPORTS', '2026-06-01 20:00:00+00', '2026-06-01 18:00:00+00', 'ON_SALE', 'https://images.unsplash.com/photo-1546519638-68e109498ffc?w=800', 20000, 12000, '2026-01-15 10:00:00+00', 2, true),
    ('b0000000-0000-0000-0000-000000000005', 'Hamilton - Broadway Show', 'The award-winning musical that changed Broadway forever. Do not throw away your shot!', 'a0000000-0000-0000-0000-000000000004', NULL, 'THEATER', '2026-05-20 19:30:00+00', '2026-05-20 19:00:00+00', 'ON_SALE', 'https://images.unsplash.com/photo-1507924538820-ede94a04019d?w=800', 3000, 2500, '2026-02-01 10:00:00+00', 4, false),
    ('b0000000-0000-0000-0000-000000000006', 'Dave Chappelle - Live Comedy Special', 'An evening of comedy brilliance with the one and only Dave Chappelle at Red Rocks.', 'a0000000-0000-0000-0000-000000000005', 'Dave Chappelle', 'COMEDY', '2026-09-05 20:00:00+00', '2026-09-05 19:00:00+00', 'DRAFT', 'https://images.unsplash.com/photo-1585699324551-f6c309eedeca?w=800', 9525, 9525, NULL, 4, false)
ON CONFLICT DO NOTHING;

-- Insert ticket tiers for Taylor Swift concert
INSERT INTO ticket_tiers (id, event_id, name, description, price, currency, total_quantity, available_quantity, max_per_user, sort_order) VALUES
    ('c0000000-0000-0000-0000-000000000001', 'b0000000-0000-0000-0000-000000000001', 'VIP Floor', 'Front row experience with meet & greet', 899.99, 'USD', 500, 450, 2, 1),
    ('c0000000-0000-0000-0000-000000000002', 'b0000000-0000-0000-0000-000000000001', 'Premium', 'Excellent views from sections 100-110', 449.99, 'USD', 3000, 2800, 4, 2),
    ('c0000000-0000-0000-0000-000000000003', 'b0000000-0000-0000-0000-000000000001', 'Standard', 'Great seats in sections 200-220', 199.99, 'USD', 8000, 7500, 4, 3),
    ('c0000000-0000-0000-0000-000000000004', 'b0000000-0000-0000-0000-000000000001', 'General Admission', 'Standing room with full venue access', 99.99, 'USD', 8500, 7750, 4, 4)
ON CONFLICT DO NOTHING;

-- Insert ticket tiers for Coldplay concert
INSERT INTO ticket_tiers (id, event_id, name, description, price, currency, total_quantity, available_quantity, max_per_user, sort_order) VALUES
    ('c0000000-0000-0000-0000-000000000005', 'b0000000-0000-0000-0000-000000000002', 'VIP', 'VIP experience with exclusive lounge', 599.99, 'USD', 1000, 800, 2, 1),
    ('c0000000-0000-0000-0000-000000000006', 'b0000000-0000-0000-0000-000000000002', 'Premium', 'Lower bowl seating', 299.99, 'USD', 5000, 4200, 6, 2),
    ('c0000000-0000-0000-0000-000000000007', 'b0000000-0000-0000-0000-000000000002', 'Standard', 'Upper bowl seating', 149.99, 'USD', 8000, 6500, 6, 3),
    ('c0000000-0000-0000-0000-000000000008', 'b0000000-0000-0000-0000-000000000002', 'General Admission', 'Floor standing', 89.99, 'USD', 5000, 3500, 6, 4)
ON CONFLICT DO NOTHING;

-- Insert ticket tiers for NBA Finals
INSERT INTO ticket_tiers (id, event_id, name, description, price, currency, total_quantity, available_quantity, max_per_user, sort_order) VALUES
    ('c0000000-0000-0000-0000-000000000009', 'b0000000-0000-0000-0000-000000000004', 'Courtside', 'Courtside seats', 2500.00, 'USD', 200, 100, 2, 1),
    ('c0000000-0000-0000-0000-000000000010', 'b0000000-0000-0000-0000-000000000004', 'Lower Bowl', 'Lower bowl seating', 750.00, 'USD', 5000, 3500, 2, 2),
    ('c0000000-0000-0000-0000-000000000011', 'b0000000-0000-0000-0000-000000000004', 'Upper Bowl', 'Upper bowl seating', 350.00, 'USD', 14800, 8400, 2, 3)
ON CONFLICT DO NOTHING;

-- Insert ticket tiers for Hamilton
INSERT INTO ticket_tiers (id, event_id, name, description, price, currency, total_quantity, available_quantity, max_per_user, sort_order) VALUES
    ('c0000000-0000-0000-0000-000000000012', 'b0000000-0000-0000-0000-000000000005', 'Orchestra', 'Front orchestra seating', 399.99, 'USD', 800, 650, 4, 1),
    ('c0000000-0000-0000-0000-000000000013', 'b0000000-0000-0000-0000-000000000005', 'Mezzanine', 'Mezzanine level', 249.99, 'USD', 1000, 850, 4, 2),
    ('c0000000-0000-0000-0000-000000000014', 'b0000000-0000-0000-0000-000000000005', 'Balcony', 'Balcony seating', 129.99, 'USD', 1200, 1000, 4, 3)
ON CONFLICT DO NOTHING;

-- Generate sample seats for Taylor Swift at MSG (sections A-D, rows 1-5, seats 1-20)
DO $$
DECLARE
    sections TEXT[] := ARRAY['A', 'B', 'C', 'D'];
    sec TEXT;
    r INTEGER;
    s INTEGER;
    tier_id UUID;
BEGIN
    FOREACH sec IN ARRAY sections LOOP
        FOR r IN 1..5 LOOP
            FOR s IN 1..20 LOOP
                -- Assign tiers based on section
                IF sec = 'A' THEN tier_id := 'c0000000-0000-0000-0000-000000000001';
                ELSIF sec = 'B' THEN tier_id := 'c0000000-0000-0000-0000-000000000002';
                ELSIF sec = 'C' THEN tier_id := 'c0000000-0000-0000-0000-000000000003';
                ELSE tier_id := 'c0000000-0000-0000-0000-000000000004';
                END IF;

                INSERT INTO seats (venue_id, event_id, tier_id, section, row_name, seat_number, status)
                VALUES (
                    'a0000000-0000-0000-0000-000000000001',
                    'b0000000-0000-0000-0000-000000000001',
                    tier_id,
                    sec,
                    r::TEXT,
                    s,
                    'AVAILABLE'
                ) ON CONFLICT DO NOTHING;
            END LOOP;
        END LOOP;
    END LOOP;
END $$;

-- Create isolated databases per microservice (ADR-002: Database-per-Service)
SELECT 'CREATE DATABASE ticket_db'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'ticket_db')\gexec

SELECT 'CREATE DATABASE order_db'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'order_db')\gexec

GRANT ALL PRIVILEGES ON DATABASE ticket_db TO ticketblitz;
GRANT ALL PRIVILEGES ON DATABASE order_db TO ticketblitz;

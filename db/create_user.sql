-- ============================================================
-- Only needed if you use your OWN Oracle install (not Docker).
-- Run as SYSTEM, connected to the pluggable database:
--   sqlplus system/<your-password>@//localhost:1521/XEPDB1   (Oracle XE 21c)
--   sqlplus system/<your-password>@//localhost:1521/FREEPDB1 (Oracle Free 23ai)
-- Then load the tables:
--   sqlplus judiciary/judiciary@//localhost:1521/XEPDB1 @Judiciary.sql
-- ============================================================
CREATE USER judiciary IDENTIFIED BY judiciary
    DEFAULT TABLESPACE users QUOTA UNLIMITED ON users;

GRANT CREATE SESSION, CREATE TABLE, CREATE PROCEDURE, CREATE TRIGGER, CREATE VIEW,
      CREATE SEQUENCE TO judiciary;

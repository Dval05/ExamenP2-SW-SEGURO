-- MySQL entrypoint already creates order_app with the password from MYSQL_PASSWORD.
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'order_app'@'%';
GRANT SELECT, INSERT ON order_db.orders TO 'order_app'@'%';
GRANT SELECT, INSERT ON order_db.order_items TO 'order_app'@'%';
GRANT SELECT, INSERT ON order_db.order_audit TO 'order_app'@'%';

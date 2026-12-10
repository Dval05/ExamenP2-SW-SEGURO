CREATE TABLE orders (
 id CHAR(36) PRIMARY KEY,
 user_id CHAR(36) NOT NULL,
 order_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
 observations VARCHAR(500),
 total DECIMAL(14,2) NOT NULL,
 version INT NOT NULL DEFAULT 0,
 created_at DATETIME(6) NOT NULL,
 updated_at DATETIME(6) NOT NULL,
 deleted_at DATETIME(6),
 CONSTRAINT ck_order_total CHECK (total > 0),
 CONSTRAINT ck_order_status CHECK (order_status IN ('PENDING','CONFIRMED','COMPLETED','CANCELLED')),
 CONSTRAINT ck_order_version CHECK (version >= 0),
 INDEX idx_order_user_id(user_id), INDEX idx_order_status(order_status), INDEX idx_order_created_at(created_at)
);
CREATE TABLE order_items (
 id CHAR(36) PRIMARY KEY,
 order_id CHAR(36) NOT NULL,
 product_id CHAR(36) NOT NULL,
 product_name VARCHAR(150) NOT NULL,
 product_sku VARCHAR(50) NOT NULL,
 unit_price DECIMAL(14,2) NOT NULL,
 quantity INT NOT NULL,
 subtotal DECIMAL(14,2) NOT NULL,
 CONSTRAINT fk_items_order FOREIGN KEY(order_id) REFERENCES orders(id),
 CONSTRAINT uq_order_item UNIQUE(order_id,product_id),
 CONSTRAINT ck_item_quantity CHECK(quantity BETWEEN 1 AND 100),
 CONSTRAINT ck_item_price CHECK(unit_price > 0),
 CONSTRAINT ck_item_subtotal CHECK(subtotal = unit_price * quantity AND subtotal > 0),
 CONSTRAINT ck_item_name CHECK(CHAR_LENGTH(TRIM(product_name)) > 0),
 CONSTRAINT ck_item_sku CHECK(CHAR_LENGTH(TRIM(product_sku)) > 0),
 INDEX idx_order_item_product_id(product_id)
);
CREATE TABLE order_audit (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 order_id CHAR(36) NOT NULL,
 actor_id CHAR(36) NOT NULL,
 correlation_id VARCHAR(64) NOT NULL,
 event_type VARCHAR(32) NOT NULL,
 total DECIMAL(14,2) NOT NULL,
 created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 CONSTRAINT fk_audit_order FOREIGN KEY(order_id) REFERENCES orders(id),
 CONSTRAINT uq_audit_creation UNIQUE(order_id,event_type),
 CONSTRAINT ck_audit_event CHECK(event_type = 'ORDER_CREATED'),
 CONSTRAINT ck_audit_total CHECK(total > 0)
);

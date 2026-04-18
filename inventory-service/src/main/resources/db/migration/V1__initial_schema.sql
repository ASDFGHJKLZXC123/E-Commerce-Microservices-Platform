CREATE TABLE inventory (
  sku              VARCHAR(50) PRIMARY KEY,
  product_id       VARCHAR(50) NOT NULL,
  available_qty    INT NOT NULL CHECK (available_qty >= 0),
  reserved_qty     INT NOT NULL DEFAULT 0 CHECK (reserved_qty >= 0),
  reorder_point    INT NOT NULL DEFAULT 10,
  version          BIGINT NOT NULL DEFAULT 0,
  updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_inventory_product ON inventory(product_id);

CREATE TABLE stock_reservations (
  id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  order_id       VARCHAR(50) NOT NULL,
  sku            VARCHAR(50) NOT NULL REFERENCES inventory(sku),
  quantity       INT NOT NULL,
  status         VARCHAR(20) NOT NULL,
  expires_at     TIMESTAMPTZ NOT NULL,
  created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX idx_reservations_order_sku ON stock_reservations(order_id, sku);
CREATE INDEX idx_reservations_expiring ON stock_reservations(status, expires_at)
  WHERE status = 'RESERVED';

CREATE TABLE stock_movements (
  id           BIGSERIAL PRIMARY KEY,
  sku          VARCHAR(50) NOT NULL,
  delta        INT NOT NULL,
  reason       VARCHAR(50) NOT NULL,
  reference_id VARCHAR(100),
  created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  created_by   VARCHAR(100)
);

CREATE INDEX idx_movements_sku_time ON stock_movements(sku, created_at DESC);

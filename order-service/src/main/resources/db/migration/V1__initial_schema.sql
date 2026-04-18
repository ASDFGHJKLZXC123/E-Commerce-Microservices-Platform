CREATE TABLE orders (
  id                  VARCHAR(50) PRIMARY KEY,
  user_id             UUID NOT NULL,
  status              VARCHAR(30) NOT NULL,
  subtotal            NUMERIC(12,2) NOT NULL,
  tax                 NUMERIC(12,2) NOT NULL DEFAULT 0,
  shipping            NUMERIC(12,2) NOT NULL DEFAULT 0,
  total               NUMERIC(12,2) NOT NULL,
  currency            VARCHAR(3) NOT NULL,
  shipping_address    JSONB,
  payment_method_id   VARCHAR(100),
  idempotency_key     VARCHAR(100),
  version             BIGINT NOT NULL DEFAULT 0,
  created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_orders_user ON orders(user_id, created_at DESC);
CREATE INDEX idx_orders_status ON orders(status) WHERE status IN ('PAYMENT_PENDING','PAID');
CREATE UNIQUE INDEX idx_orders_idempotency ON orders(user_id, idempotency_key)
  WHERE idempotency_key IS NOT NULL;

CREATE TABLE order_items (
  id          BIGSERIAL PRIMARY KEY,
  order_id    VARCHAR(50) NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
  sku         VARCHAR(50) NOT NULL,
  product_id  VARCHAR(50) NOT NULL,
  name        VARCHAR(255) NOT NULL,
  quantity    INT NOT NULL CHECK (quantity > 0),
  unit_price  NUMERIC(12,2) NOT NULL,
  line_total  NUMERIC(12,2) NOT NULL
);

CREATE INDEX idx_order_items_order ON order_items(order_id);

CREATE TABLE order_status_history (
  id          BIGSERIAL PRIMARY KEY,
  order_id    VARCHAR(50) NOT NULL REFERENCES orders(id),
  from_status VARCHAR(30),
  to_status   VARCHAR(30) NOT NULL,
  reason      TEXT,
  changed_by  VARCHAR(100),
  changed_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_status_history_order ON order_status_history(order_id, changed_at);

CREATE TABLE event_outbox (
  id             BIGSERIAL PRIMARY KEY,
  aggregate_id   VARCHAR(50) NOT NULL,
  event_type     VARCHAR(100) NOT NULL,
  topic          VARCHAR(100) NOT NULL,
  payload        JSONB NOT NULL,
  correlation_id VARCHAR(100),
  published      BOOLEAN NOT NULL DEFAULT FALSE,
  created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  published_at   TIMESTAMPTZ
);

CREATE INDEX idx_outbox_unpublished ON event_outbox(created_at) WHERE published = FALSE;

CREATE TABLE payments (
  id                       VARCHAR(50) PRIMARY KEY,
  order_id                 VARCHAR(50) NOT NULL UNIQUE,
  user_id                  UUID NOT NULL,
  amount                   NUMERIC(12,2) NOT NULL,
  currency                 VARCHAR(3) NOT NULL,
  status                   VARCHAR(30) NOT NULL,
  provider                 VARCHAR(30) NOT NULL,
  provider_payment_id      VARCHAR(100) UNIQUE,
  idempotency_key          VARCHAR(100) UNIQUE NOT NULL,
  failure_reason           TEXT,
  created_at               TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at               TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  version                  BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_payments_order ON payments(order_id);
CREATE INDEX idx_payments_user ON payments(user_id, created_at DESC);

CREATE TABLE payment_events (
  id                BIGSERIAL PRIMARY KEY,
  payment_id        VARCHAR(50) NOT NULL REFERENCES payments(id),
  event_type        VARCHAR(50) NOT NULL,
  provider_event_id VARCHAR(100) UNIQUE,
  payload           JSONB NOT NULL,
  received_at       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE refunds (
  id                   VARCHAR(50) PRIMARY KEY,
  payment_id           VARCHAR(50) NOT NULL REFERENCES payments(id),
  amount               NUMERIC(12,2) NOT NULL,
  reason               TEXT,
  status               VARCHAR(30) NOT NULL,
  provider_refund_id   VARCHAR(100) UNIQUE,
  created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_refunds_payment ON refunds(payment_id);

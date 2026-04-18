CREATE TABLE notifications (
  id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id       UUID,
  event_id      VARCHAR(100) NOT NULL,
  event_type    VARCHAR(100) NOT NULL,
  channel       VARCHAR(20) NOT NULL,
  recipient     VARCHAR(255) NOT NULL,
  template      VARCHAR(100) NOT NULL,
  status        VARCHAR(20) NOT NULL,
  provider_id   VARCHAR(100),
  attempt_count INT NOT NULL DEFAULT 0,
  last_error    TEXT,
  created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  sent_at       TIMESTAMPTZ
);

CREATE UNIQUE INDEX idx_notifications_idempotent ON notifications(event_id, channel);
CREATE INDEX idx_notifications_user ON notifications(user_id, created_at DESC);
CREATE INDEX idx_notifications_failed ON notifications(status) WHERE status = 'FAILED';

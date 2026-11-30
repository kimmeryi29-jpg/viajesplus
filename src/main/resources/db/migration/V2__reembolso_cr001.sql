-- ViajesPlus · V2 · CR-001 Cancelación con reembolso (T019, ADR-005, RN-08)
-- Solo agrega columnas: no se pierde ningún dato anterior (HU-36).
ALTER TABLE reservation ADD COLUMN refund_percent NUMERIC(5,2);
ALTER TABLE reservation ADD COLUMN refund_amount  NUMERIC(12,2);
ALTER TABLE reservation ADD COLUMN cancelled_at   TIMESTAMP WITH TIME ZONE;
ALTER TABLE reservation ADD CONSTRAINT ck_reservation_refund
    CHECK (refund_percent IS NULL OR refund_percent IN (0, 50, 100));

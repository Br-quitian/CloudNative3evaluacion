CREATE TABLE transacciones (
 id UUID PRIMARY KEY, owner_id VARCHAR(200) NOT NULL, request_key VARCHAR(100) NOT NULL,
 usuario VARCHAR(100) NOT NULL, monto NUMERIC(14,2) NOT NULL CHECK(monto>0), origen VARCHAR(12) NOT NULL,
 created_at TIMESTAMP WITH TIME ZONE NOT NULL,
 kafka_published BOOLEAN NOT NULL DEFAULT FALSE, rabbit_published BOOLEAN NOT NULL DEFAULT FALSE,
 kafka_consumed BOOLEAN NOT NULL DEFAULT FALSE, rabbit_consumed BOOLEAN NOT NULL DEFAULT FALSE,
 attempts INTEGER NOT NULL DEFAULT 0, next_attempt_at TIMESTAMP WITH TIME ZONE NOT NULL,
 last_error VARCHAR(160), version BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT uq_transaccion_request UNIQUE(owner_id,request_key)
);
CREATE INDEX ix_transaccion_owner ON transacciones(owner_id,created_at);
CREATE INDEX ix_transaccion_pending ON transacciones(next_attempt_at) WHERE NOT kafka_published OR NOT rabbit_published;

-- Orders (transactions) now follow the whole purchase: reserve, pay (held), release or refund
ALTER TABLE transactions ADD COLUMN seller_payout DECIMAL(19, 2) NOT NULL DEFAULT 0;
ALTER TABLE transactions ADD COLUMN reserved_until TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW();
ALTER TABLE transactions ADD COLUMN paid_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE transactions ADD COLUMN released_at TIMESTAMP WITHOUT TIME ZONE;

CREATE INDEX IF NOT EXISTS idx_offers_ticket_status ON offers (ticket_id, status);
CREATE INDEX IF NOT EXISTS idx_transactions_status ON transactions (status);

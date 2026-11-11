-- Pedido do Douglas (10/11/2026, opção "A"): saber quem usa o modo offline no Monitoramento.
-- Duas colunas novas em monitoring_entries; nada antigo muda (lançamentos existentes ficam offline = false, sem horário).
-- Valem para o ÚLTIMO envio do lançamento: o servidor regrava os dois a cada PUT que muda o lançamento.
ALTER TABLE monitoring_entries ADD COLUMN offline boolean NOT NULL DEFAULT false;
ALTER TABLE monitoring_entries ADD COLUMN device_at timestamptz NULL;

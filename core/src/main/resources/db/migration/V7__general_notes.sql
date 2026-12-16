-- Note generali (bacheca): senza progetto. Le righe di storico delle note generali hanno project_id null.
ALTER TABLE note ALTER COLUMN project_id DROP NOT NULL;
ALTER TABLE history_entry ALTER COLUMN project_id DROP NOT NULL;

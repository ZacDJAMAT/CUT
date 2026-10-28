-- Exécuté hors transaction, après l'insertion en lot.
INSERT INTO cards_fts (cards_fts) VALUES ('optimize');
ANALYZE;
PRAGMA optimize;
VACUUM;

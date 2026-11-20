-- DDL de cut_database.db. IDENTITY_HASH et SCHEMA_VERSION sont substitués par database.py avant exécution.
-- page_size doit précéder toute création de table pour être pris en compte.
PRAGMA page_size = 4096;
PRAGMA encoding = 'UTF-8';
PRAGMA foreign_keys = ON;

CREATE TABLE rarities (
    id INTEGER PRIMARY KEY NOT NULL,
    code TEXT NOT NULL,
    drop_weight REAL NOT NULL
);

CREATE TABLE cards (
    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    tmdb_id INTEGER NOT NULL,
    media_type INTEGER NOT NULL,
    title TEXT NOT NULL,
    release_year INTEGER,
    image_path TEXT NOT NULL,
    rarity_id INTEGER NOT NULL,
    notoriety_score REAL NOT NULL,
    vote_average REAL,
    vote_count INTEGER,
    mythic_title TEXT,
    mythic_description TEXT,
    -- Stats de combat : laissées à NULL par ce pipeline, écrites ensuite par apply_card_stats.py (formule Kotlin).
    cost INTEGER,
    atk INTEGER,
    pv INTEGER,
    actor_bonus INTEGER,
    director_bonus INTEGER,
    atk_share REAL,
    stats_version INTEGER,
    -- Saga, spécialité d'une personne (0 acteur, 1 réalisateur) : laissés à NULL ici, écrits par apply_card_links.py.
    saga_id INTEGER,
    saga_name TEXT,
    person_role INTEGER,
    -- Détails d'ouverture de pack (genres séparés par '|'), laissés à NULL ici, écrits par enrich_card_details.py.
    release_date TEXT,
    genres TEXT,
    birth_date TEXT,
    death_date TEXT,
    birth_place TEXT,
    FOREIGN KEY (rarity_id) REFERENCES rarities (id) ON UPDATE NO ACTION ON DELETE NO ACTION
);

CREATE INDEX idx_cards_rarity ON cards (rarity_id);
CREATE INDEX idx_cards_rarity_media ON cards (rarity_id, media_type);
CREATE INDEX idx_cards_year_rarity ON cards (release_year, rarity_id);

-- Liens de casting réels personne <-> œuvre (remplis par apply_card_links.py).
CREATE TABLE card_links (
    person_card_id INTEGER NOT NULL,
    work_card_id INTEGER NOT NULL,
    PRIMARY KEY (person_card_id, work_card_id),
    FOREIGN KEY (person_card_id) REFERENCES cards (id) ON UPDATE NO ACTION ON DELETE NO ACTION,
    FOREIGN KEY (work_card_id) REFERENCES cards (id) ON UPDATE NO ACTION ON DELETE NO ACTION
);

CREATE INDEX idx_card_links_work ON card_links (work_card_id);

-- Table interne Room : sans elle (ou avec un hash différent), createFromAsset lève
-- "IllegalStateException: Room cannot verify the data integrity".
CREATE TABLE room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT);
INSERT OR REPLACE INTO room_master_table (id, identity_hash) VALUES (42, '${IDENTITY_HASH}');

-- Recherche plein texte FTS4 en "external content" (l'index ne duplique pas le texte de `cards`).
-- FTS4 et non FTS5 : le SQLite système d'Android n'embarque pas le module fts5.
CREATE VIRTUAL TABLE cards_fts USING fts4(
    content="cards",
    title,
    tokenize=unicode61
);

CREATE TRIGGER cards_fts_bu BEFORE UPDATE ON cards BEGIN
    DELETE FROM cards_fts WHERE docid = old.id;
END;

CREATE TRIGGER cards_fts_bd BEFORE DELETE ON cards BEGIN
    DELETE FROM cards_fts WHERE docid = old.id;
END;

CREATE TRIGGER cards_fts_au AFTER UPDATE ON cards BEGIN
    INSERT INTO cards_fts (docid, title) VALUES (new.id, new.title);
END;

CREATE TRIGGER cards_fts_ai AFTER INSERT ON cards BEGIN
    INSERT INTO cards_fts (docid, title) VALUES (new.id, new.title);
END;

PRAGMA user_version = ${SCHEMA_VERSION};

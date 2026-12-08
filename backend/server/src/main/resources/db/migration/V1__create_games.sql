-- First schema (D-01): games with hashed tokens, setups and moves. Positions are never stored;
-- they are derived from the setups and the moves (D-01.2).

CREATE TABLE game (
    id               uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at       timestamptz NOT NULL DEFAULT now(),
    -- SHA-256 hashes of the tokens; the tokens themselves are never stored.
    -- join_token_hash becomes NULL when player 2 joins (single use, P-02).
    join_token_hash  bytea       UNIQUE CHECK (octet_length(join_token_hash) = 32),
    red_token_hash   bytea       NOT NULL UNIQUE CHECK (octet_length(red_token_hash) = 32),
    blue_token_hash  bytea       UNIQUE CHECK (octet_length(blue_token_hash) = 32)
);

-- One row per placed piece (R-03.1: one piece per square). The piece codes are engine's.
CREATE TABLE setup_piece (
    game_id  uuid    NOT NULL REFERENCES game (id) ON DELETE CASCADE,
    colour   text    NOT NULL CHECK (colour IN ('RED', 'BLUE')),
    square   text    NOT NULL CHECK (square ~ '^[A-J]([1-9]|10)$'),
    piece    text    NOT NULL,
    PRIMARY KEY (game_id, square)
);

-- Accepted moves only (I-03), in order. Odd move numbers are Red's (R-04.1, R-04.2).
-- The primary key on (game_id, move_number) makes one of two simultaneous moves fail.
CREATE TABLE move (
    game_id      uuid        NOT NULL REFERENCES game (id) ON DELETE CASCADE,
    move_number  integer     NOT NULL CHECK (move_number > 0),
    from_square  text        NOT NULL CHECK (from_square ~ '^[A-J]([1-9]|10)$'),
    to_square    text        NOT NULL CHECK (to_square ~ '^[A-J]([1-9]|10)$'),
    created_at   timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (game_id, move_number),
    CHECK (from_square <> to_square)
);

-- For removing games without a move for 7 days (P-10.1), checked when a game is created.
CREATE INDEX game_created_at_idx ON game (created_at);
CREATE INDEX move_game_created_at_idx ON move (game_id, created_at);

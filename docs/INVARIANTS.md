# Invariants

Rules that cut across every feature and that no feature plan repeats. A plan that touches an invariant names it; it never weakens the guard.

Not invariants, because another check already covers them: `engine` uses only the JDK (architecture test); positions are immutable (a design choice in `engine`); migrations stay compatible with the previous release (checked when the plan is reviewed).

| No. | Invariant | Guard | Active from |
| --- | --- | --- | --- |
| I-01 | The frontend contains no game rules | Review of the diff. Two static checks narrow where a rule could hide, but can't see one: Steiger (FSD layers) and an ESLint import rule (game types come only from `shared/api`, the types generated from the API contract) | Phase 0 |
| I-02 | The server never sends the rank of a hidden piece to the client | An integration test that checks every message to a player | Phase 2 |
| I-03 | A move only enters the database after `engine` has approved it | An integration test with Testcontainers | Phase 2 |

## I-01: the frontend contains no game rules

The server decides every move and sends the allowed moves; the frontend only shows them. So the frontend never decides whether a move is legal, who wins an attack, or when the game ends. It gets game data only as the generated types in `shared/api` and shows what the server sent.

No static check can recognise a game rule: `if (attacker.rank > defender.rank)` in a component passes Steiger and ESLint. The guard is the person who reads the diff. What the frontend may know is how to draw: the board is a grid of 10 by 10 with the columns A to J, and the server sends which squares are lakes.

## I-02: the server never sends the rank of a hidden piece

Only `game` sees ranks. When it builds a player's view, an opponent's piece carries its rank only in the turn in which an attack or a Scout move of more than one square reveals it (R-06.5, R-09.3); after that turn it is hidden again. This holds for every message type, including error messages and the position after reconnecting (P-06.1). The guard checks every outgoing message type to a player, and that a foreign or missing token is refused (P-03).

## I-03: a move enters the database only after `engine` approved it

`game` passes every setup, move and surrender to `engine` (P-04.1) and stores it only when `engine` accepts it. The primary key on (game, move number) refuses one of two simultaneous moves. The guard tries to store a rejected move and an out-of-turn move, and checks that the database is unchanged.

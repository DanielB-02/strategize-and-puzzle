# Strategize and Puzzle basics: requirements and acceptance criteria

Nov 30, 2026 · @Daniel

## Overview

This document holds every requirement for the basic version: two players who play a full game against each other through a link. The rules follow the ISF Game Rules where they are explicit, and the [Strategus rules](https://strategus.appspot.com/rules.html) elsewhere. The way of working is in `docs/project-plan.md`; every feature plan takes its requirements and criteria from here.

- **Numbering:** R for game rules, P for game and players, D for storage, F for frontend, N for limits and performance. Phase 0's walking skeleton uses P-01, F-01 and F-02.1; phase 1 builds the R requirements; phase 2 the rest. A criterion has the ID of its requirement plus a sequence number (R-06.2).
- **Criteria:** only what the requirement adds. A general rule (such as not crossing a lake) appears once, under its own requirement. A concept is introduced where it is first needed, so a reference only ever points back to an earlier requirement.

## Game rules (R)

One requirement per rule, in build order: each builds only on the ones above it, and feature plans follow the same order. These belong to `engine` and get golden files.

**R-01 Board.** The game is played on a 10×10 board with two lakes.

- R-01.1 The board has columns A to J and rows 1 to 10.
- R-01.2 The lakes are on C5, D5, C6, D6 and G5, H5, G6, H6.
- R-01.3 No piece can stand on, enter or cross a lake.

**R-02 Pieces.** Each player has 40 pieces in their own colour, Red or Blue.

- R-02.1 Pieces with a rank, with rank and number: Marshal (10) 1, General (9) 1, Colonel (8) 2, Major (7) 3, Captain (6) 4, Lieutenant (5) 4, Sergeant (4) 4, Miner (3) 5, Scout (2) 8, Spy (1) 1.
- R-02.2 Pieces without a rank, with symbol and number: Bomb (B) 6, Flag (F) 1.

**R-03 Setup.** Each player places all their pieces, hidden from the opponent.

- R-03.1 A setup contains exactly the 40 pieces from R-02, one per square, on the player's own four rows: Red on rows 1 to 4, Blue on rows 7 to 10. Coordinates are absolute: row 1 is always Red's back row, whichever player is looking.
- R-03.2 Of the opponent's pieces, a player sees only where they stand, not their rank.
- R-03.3 The game starts when both players have submitted a setup.

**R-04 Turns.** Red has the first turn; after that, the players take turns.

- R-04.1 Red makes the first move.
- R-04.2 After each move, the other player is to move.
- R-04.3 In each turn, the player to move makes exactly one move; passing is not allowed.

**R-05 Movement.** A piece moves one square in a straight line.

- R-05.1 A piece moves one square forward, backward, left or right, never diagonally.
- R-05.2 A piece never moves onto a square with a piece of its own colour.
- R-05.3 Bombs and the Flag never move.

**R-06 Attack.** Moving onto an enemy piece is an attack; the higher rank wins.

- R-06.1 A move onto a square with an enemy piece is an attack.
- R-06.2 If the attacker has the higher rank, the defender is removed and the attacker moves onto its square.
- R-06.3 If the defender has the higher rank, the attacker is removed and the defender stays.
- R-06.4 If the ranks are equal, both pieces are removed.
- R-06.5 An attack reveals the ranks of both pieces to both players, during that turn only; after that turn they are hidden again.
- R-06.6 Removed pieces of both players are visible to both players.

**R-07 Bomb and Flag.** The pieces without a rank have their own attack rules.

- R-07.1 A piece that attacks a Bomb is removed and the Bomb stays, unless the attacker is a Miner.
- R-07.2 A Miner that attacks a Bomb removes it and moves onto its square.
- R-07.3 Any piece that attacks the Flag captures it.

**R-08 Spy.** The Spy beats the Marshal, but only when the Spy attacks.

- R-08.1 A Spy that attacks the Marshal captures it. This is the only exception to R-06 for the Spy.

**R-09 Scout.** A Scout can move several squares and attack in the same move.

- R-09.1 A Scout moves any number of empty squares in a straight line.
- R-09.2 A Scout's move may end on the first enemy piece in that line; that is an attack (R-06).
- R-09.3 When a Scout moves more than one square, its rank is revealed as with an attack (R-06.5).

**R-10 Two-squares rule.** A piece may not keep moving back and forth.

- R-10.1 A piece may not move more than three times in a row between the same two squares, regardless of what the opponent does; attacking moves count too. Only the fourth move is illegal; the piece may still move elsewhere.
- R-10.2 For a Scout, a move starts on its start square plus every square it passes over, and ends on its end square plus every square it passes over.

**R-11 More-squares rule.** Endless chasing is not allowed.

- R-11.1 To threaten is to move a piece next to an enemy piece (in front, behind or beside). To evade is to move the threatened piece away in the directly following move.
- R-11.2 A continuous chase is the same player non-stop threatening one or more enemy pieces that keep evading, with one or more pieces. A chasing move is a move in a continuous chase that threatens a piece that was evading during that chase.
- R-11.3 A chasing move that would lead to a position that already occurred during the same continuous chase is illegal. A position is the whole board plus who is to move.
- R-11.4 A move that is not a chasing move ends the continuous chase.
- R-11.5 Exception: a chasing move back to the square the chasing piece came from in the directly preceding turn is always allowed, unless it breaks R-10.

**R-12 End of the game.** A game ends with a win or a draw.

- R-12.1 Whoever captures the opponent's Flag wins immediately.
- R-12.2 A player has no legal move when R-05 to R-11 leave them none. If only one player has no legal move, the other player wins.
- R-12.3 If neither player has a legal move, the game is a draw, also when an attack removes the last pieces of both players that could move.
- R-12.4 A player can surrender at any moment; the opponent wins.
- R-12.5 After the end, no move is legal.

## Game and players (P)

These belong to `server`. There are no accounts: a player is recognised by a secret token in their browser.

**P-01 Create a game.** A player can start a new game and gets a link to invite an opponent.

- P-01.1 A new game gets an invite link with a random token of at least 128 bits, so the link cannot be guessed.
- P-01.2 The creator plays Red and gets a secret player token, which their browser keeps.

**P-02 Join.** A second player joins by opening the link.

- P-02.1 The first person to open the link becomes the second player, plays Blue and gets their own secret player token.
- P-02.2 Anyone who opens the link after that is told the game is full, and can see or do nothing.

**P-03 Player identity.** For every message, the server knows which player sent it.

- P-03.1 Every message carries the sender's player token; a message without a valid token is rejected.
- P-03.2 A token acts only for its own player: it cannot make moves for the other player or receive their information.
- P-03.3 A player who loses their token cannot rejoin the game.

**P-04 Actions.** The server has `engine` judge every action of a player.

- P-04.1 The server passes every setup, move and surrender to `engine`. A rejected action gets the reason and changes nothing.

**P-05 Updates.** The server tells each player what they need to play.

- P-05.1 Before the setup, each player gets the squares and the pieces they must place.
- P-05.2 After every accepted action, both players get the new position for their own side.
- P-05.3 The player to move also gets the legal moves of each of their pieces.

**P-06 Hidden information.** No message reveals what the rules hide (invariant I-02).

- P-06.1 No message to a player contains the rank of an enemy piece, except in the turn in which R-06.5 or R-09.3 reveals it. This applies to every message type, including error messages and the position after reconnecting.

**P-07 Concurrency.** Messages that arrive at the same time do not disrupt the game.

- P-07.1 The actions for one game are handled one at a time; each is checked against the position the previous one left.

**P-08 Reconnect.** A player can continue after a dropped connection.

- P-08.1 When the connection drops, including through the Cloud Run timeout, the client reconnects automatically with its player token.
- P-08.2 After reconnecting, the player gets the current position for their side.
- P-08.3 The opponent sees that the other player is temporarily away and back again.

**P-09 End of game.** Both players learn how the game ended.

- P-09.1 When the game ends (R-12), both players get the result and the reason: Flag captured, no legal move, draw or surrender.

**P-10 Abandoned games.** Games that nobody plays are cleaned up.

- P-10.1 A game without a move for 7 days ends without a winner and is deleted.

## Storage (D)

Games are stored in Postgres on Neon, so a restart or deploy does not lose running games.

**D-01 Store a game.** Each game is stored with everything needed to rebuild it.

- D-01.1 For each game, the two setups and all accepted moves are stored in order, plus the player tokens (hashed), the colours and the result.
- D-01.2 The position is not stored, but derived from the setups and moves.

**D-02 Consistent storage.** The database only ever holds a legal game (invariant I-03).

- D-02.1 An accepted action and its effect on the game are stored together, or not at all.

**D-03 Recovery after restart.** After a server restart, every running game continues where it was.

- D-03.1 After a restart, the derived position equals the position before, including who is to move, the history R-10 and R-11 need, and any rank revealed in the current turn.

## Frontend (F)

The frontend shows what the server sends and contains no game rules (invariant I-01). Usability in the sense of Interaction capability comes later; this section only covers what is needed to play a game.

**F-01 Invite.** The creator can easily share the invite link.

- F-01.1 After creating a game, the creator sees the link with a button to copy it.

**F-02 Board.** The player sees the board as the server sends it.

- F-02.1 The board shows 10×10 squares with the lakes, with the player's own side at the bottom: Blue sees the board turned 180 degrees, with the coordinates turned along.
- F-02.2 Pieces, ranks and removed pieces are shown exactly as the server sends them.

**F-03 Set up.** The player places their pieces before the game starts.

- F-03.1 The player places the pieces the server sent on the squares the server sent (P-05.1).
- F-03.2 The button to submit the setup only works when every piece is placed.
- F-03.3 If the server rejects the setup, the player sees the reason.

**F-04 Make a move.** The player picks a piece and a target.

- F-04.1 After picking an own piece, the player sees the squares it can move to, from the legal moves the server sent (P-05.3).
- F-04.2 A player who is not to move cannot pick a piece.
- F-04.3 If the server rejects a move, the player sees the reason.

**F-05 Show a battle.** After an attack, the player sees what happened.

- F-05.1 The outcome of an attack (won, lost, both removed) is shown during that turn, as the server reports it.

**F-06 Surrender.** The player can give up from the screen.

- F-06.1 A surrender button asks for confirmation and then sends the surrender to the server.

**F-07 Status.** The player always knows the state of the game.

- F-07.1 The player sees whether they are waiting for an opponent, a setup or a move, and who is to move.
- F-07.2 The player sees when the connection is lost and when it is back.
- F-07.3 At the end, the player sees the result and the reason.

## Limits and performance (N)

These protect the server and the free tier of the hosting. The numbers are starting values to adjust.

**N-01 Message size.** The server does not process oversized messages.

- N-01.1 A WebSocket message larger than 8 kB is rejected without crashing the server.

**N-02 Rate limit.** A player cannot flood the server.

- N-02.1 If a connection sends more than 10 messages per second, the extra messages are rejected.

**N-03 Number of games.** The number of games stays within bounds.

- N-03.1 With 100 running games, the server refuses a new game with a clear message.

**N-04 Move speed.** A move feels instant.

- N-04.1 The server processes a move, including storing it, within 200 ms.

**N-05 Cold start.** The app is usable after a quiet period.

- N-05.1 After a period without use, the frontend shows a loading state until the server responds.
- N-05.2 The first response after a cold start is measured after every deploy.

## Sources

- ISF Game Rules (PDF, provided by you): articles 5, 7.4, 8.1, 10, 11, 12, 14.1 and 17
- [Strategus: Stratego rules](https://strategus.appspot.com/rules.html): base rules where ISF is silent
- `docs/project-plan.md`: way of working, guardrails and invariants (I-01 to I-03)

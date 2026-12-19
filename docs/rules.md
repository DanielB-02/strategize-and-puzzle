# Game rules

Copy of the game rules section of `docs/requirements.md`. The rules follow the ISF Game Rules where they are explicit, and the [Strategus rules](https://strategus.appspot.com/rules.html) elsewhere.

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

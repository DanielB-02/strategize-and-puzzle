# Position format

Used in examples, golden files (.given.txt, .approved.txt) and test output.

## Layout
Five header lines, always all five and always in this order, then a blank line, then the board:

to move: Red | Blue
state: ongoing | won by <colour> (<reason>) | draw (no legal move)
two-squares Red: none | <square>-<square> <n>
two-squares Blue: none | <square>-<square> <n>
event: none | <what happened>

    A   B   C   D   E   F   G   H   I   J
10  .   .   .   .   .   .   .   .   .   .
 9  .   .   .   .   .   .   .   .   .   .
 8  .   .   .   .   .   .   .   .   .   .
 7  .   .   .   .   .   .   .   .   .   .
 6  .   .   ~   ~   .   .   ~   ~   .   .
 5  .   .   ~   ~   .   .   ~   ~   .   .
 4  .   .   .   .   .   .   .   .   .   .
 3  .   .   .   .   .   .   .   .   .   .
 2  .   .   .   .   .   .   .   .   .   .
 1  .   .   .   .   .   .   .   .   .   .

Reasons for a win: flag captured, no legal move, surrender.
two-squares counts a player's moves in a row between the same two squares (R-10); the 4th is illegal. It is
"none" when that count is 0.
event is what the last move did (see Events); "none" in a position where nothing was played yet.

The header is complete from the first feature on. A line whose rule isn't built yet has its neutral value
(none, ongoing), so a later feature never changes the files of an earlier one.

## History
For rules that look at earlier moves (R-10.2, R-11), a .given.txt may instead hold
a start position followed by the moves that led to the position under test:

moves:
B2-B5
G7-G6
B5-B2

## Squares
- Columns A to J from left to right; row 10 at the top, row 1 at the bottom.
  Red sets up on rows 1 to 4, Blue on rows 7 to 10.
- Every square is 4 characters wide; spaces at the end of a line are removed.
- . is an empty square, ~ a lake (C5, D5, C6, D6, G5, H5, G6, H6).

## Pieces
Colour letter (R or B) followed by the rank:
10 Marshal, 9 General, 8 Colonel, 7 Major, 6 Captain, 5 Lieutenant,
4 Sergeant, 3 Miner, 2 Scout, 1 Spy, B Bomb, F Flag.
R? or B? is a piece whose rank the player cannot see. It appears only in what
the server sends a player, never in a golden file.

## Moves
B2-B5 is a move, B2xB7 an attack.

## Short outcomes
For an example whose outcome isn't a board, one line the test can check:
legal moves from <square>: <n>
illegal: <reason>

## Events
<move>, <attacker> attacks <defender>, <defender> removed
<move>, <attacker> attacks <defender>, <attacker> removed
<move>, <attacker> attacks <defender>, both removed
<move>, <attacker> captures the flag
<move>, <scout> revealed                (a Scout that moved more than one square)

/**
 * Game orchestration: the only package that uses {@code engine} and sees ranks. Derives a player's colour
 * from the seat token, asks {@code engine} to approve every move and only then stores it (I-03). Builds each
 * player's view without the ranks of hidden pieces (I-02).
 */
package io.github.danielb_02.strategizeandpuzzle.server.game;

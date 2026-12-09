package io.github.danielb_02.strategizeandpuzzle.server.api;

import io.github.danielb_02.strategizeandpuzzle.server.game.GameService;
import io.github.danielb_02.strategizeandpuzzle.server.game.TooManyGamesException;
import io.github.danielb_02.strategizeandpuzzle.server.message.out.GameCreated;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Games over REST. Moves go over the WebSocket. */
@RestController
@RequestMapping("/api/games")
class GameController {

    private final GameService games;

    GameController(GameService games) {
        this.games = games;
    }

    /** Creates a game. The answer holds the tokens, so no cache may keep it. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ResponseEntity<GameCreated> create() {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(games.create());
    }

    /** The maximum number of games exists (N-03.1). */
    @ExceptionHandler
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    ProblemDetail tooManyGames(TooManyGamesException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }
}

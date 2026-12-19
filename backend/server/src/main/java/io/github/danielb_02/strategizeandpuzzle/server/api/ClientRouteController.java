package io.github.danielb_02.strategizeandpuzzle.server.api;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Routes that the frontend handles itself. The invite link is such a route, so the server answers it with the
 * frontend's index.html (review finding 1.2).
 */
@Controller
class ClientRouteController {
    @GetMapping("/join/{gameId}")
    String join() {
        return "forward:/index.html";
    }
}

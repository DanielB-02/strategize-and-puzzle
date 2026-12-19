// The browser's secret seat token per game (docs/brief.md: each browser holds a secret seat token).
const key = (gameId: string) => `seat:${gameId}`

export function saveSeatToken(gameId: string, token: string): void {
  localStorage.setItem(key(gameId), token)
}

export function loadSeatToken(gameId: string): string | null {
  return localStorage.getItem(key(gameId))
}

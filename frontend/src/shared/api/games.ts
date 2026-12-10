import type { components } from './schema'

export type GameCreated = components['schemas']['GameCreated']

/** POST /api/games: creates a game for player 1. The answer holds the seat and join tokens. */
export async function createGame(): Promise<GameCreated> {
  const response = await fetch('/api/games', { method: 'POST' })
  if (response.status !== 201) {
    throw new Error(`Creating a game failed (${response.status})`)
  }
  return (await response.json()) as GameCreated
}

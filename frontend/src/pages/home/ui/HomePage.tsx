import { useState } from 'react'
import { createGame, type GameCreated } from '@/shared/api'
import { saveSeatToken } from '@/shared/lib'

type Props = { onCreated: (game: GameCreated) => void }

export function HomePage({ onCreated }: Props) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function create() {
    setBusy(true)
    setError(null)
    try {
      const game = await createGame()
      saveSeatToken(game.gameId, game.seatToken)
      onCreated(game)
    } catch {
      setError('The game could not be created. Try again.')
      setBusy(false)
    }
  }

  return (
    <main>
      <h1>Strategize and Puzzle</h1>
      <button type="button" onClick={() => void create()} disabled={busy}>
        Create game
      </button>
      {error && <p role="alert">{error}</p>}
    </main>
  )
}

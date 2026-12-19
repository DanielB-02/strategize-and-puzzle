import { useState } from 'react'
import type { GameCreated } from '@/shared/api'
import { Board } from './Board'

type Props = { game: GameCreated }

/** After creating a game: the invite link for player 2 (F-01.1) and the still empty board (F-02.1). */
export function GamePage({ game }: Props) {
  const [copyResult, setCopyResult] = useState<'copied' | 'failed' | null>(null)
  // The join token goes in the fragment, so it never reaches a server log.
  const invite = `${window.location.origin}/join/${game.gameId}#${game.joinToken}`

  async function copy() {
    // The browser can refuse: no permission, or no clipboard at all outside HTTPS and localhost.
    try {
      await navigator.clipboard.writeText(invite)
      setCopyResult('copied')
    } catch {
      setCopyResult('failed')
    }
  }

  return (
    <main>
      <h1>Strategize and Puzzle</h1>
      <p>
        Send this link to your opponent. It works once.
        <br />
        <input aria-label="Invite link" readOnly value={invite} size={80} onFocus={(e) => e.target.select()} />{' '}
        <button type="button" onClick={() => void copy()}>
          Copy link
        </button>{' '}
        {copyResult === 'copied' && <span role="status">Copied.</span>}
        {copyResult === 'failed' && <span role="alert">Copying failed. Select the link and copy it yourself.</span>}
      </p>
      <Board lakes={game.lakes} />
    </main>
  )
}

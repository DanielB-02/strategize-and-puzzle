import { useState } from 'react'
import { GamePage } from '@/pages/game'
import { HomePage } from '@/pages/home'
import { JoinPage } from '@/pages/join'
import type { GameCreated } from '@/shared/api'

export function App() {
  const [game, setGame] = useState<GameCreated | null>(null)
  // The invite link (/join/<game>#<join token>) is the only route so far; a router comes when a second one does.
  if (window.location.pathname.startsWith('/join/')) {
    return <JoinPage />
  }
  return game ? <GamePage game={game} /> : <HomePage onCreated={setGame} />
}

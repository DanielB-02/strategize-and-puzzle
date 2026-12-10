import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import { HomePage } from './HomePage'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  localStorage.clear()
})

const game = { gameId: 'g-1', seatToken: 'seat-1', joinToken: 'join-1', lakes: ['C5'] }

test('shows the game title as the main heading', () => {
  render(<HomePage onCreated={() => {}} />)

  expect(screen.getByRole('heading', { level: 1 }).textContent).toBe('Strategize and Puzzle')
})

test('creates a game, keeps the seat token in this browser and hands the game on', async () => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify(game), { status: 201 })))
  const onCreated = vi.fn()
  render(<HomePage onCreated={onCreated} />)

  fireEvent.click(screen.getByRole('button', { name: 'Create game' }))

  await waitFor(() => expect(onCreated).toHaveBeenCalledWith(game))
  expect(fetch).toHaveBeenCalledWith('/api/games', { method: 'POST' })
  expect(localStorage.getItem('seat:g-1')).toBe('seat-1')
})

test('says so when the server refuses', async () => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('', { status: 503 })))
  render(<HomePage onCreated={() => {}} />)

  fireEvent.click(screen.getByRole('button', { name: 'Create game' }))

  expect((await screen.findByRole('alert')).textContent).toContain('could not be created')
})

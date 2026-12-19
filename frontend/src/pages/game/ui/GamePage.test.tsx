import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import { GamePage } from './GamePage'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

const game = { gameId: 'g-1', seatToken: 'seat-1', joinToken: 'join-1', lakes: ['C5', 'D5'] }

test('shows an invite link with the join token in the fragment, never the seat token', () => {
  render(<GamePage game={game} />)

  const link = (screen.getByLabelText('Invite link') as HTMLInputElement).value
  expect(link).toBe(`${window.location.origin}/join/g-1#join-1`)
  expect(link).not.toContain('seat-1')
})

test('shows an empty board of 100 squares with the lakes the server sent', () => {
  render(<GamePage game={game} />)

  const board = screen.getByRole('table', { name: 'Board' })
  expect(board.querySelectorAll('td[data-square]')).toHaveLength(100)
  expect([...board.querySelectorAll('td.lake')].map((td) => td.getAttribute('data-square'))).toEqual(['C5', 'D5'])
})

test('F-01.1 copies the invite link with the button', async () => {
  const writeText = vi.fn().mockResolvedValue(undefined)
  vi.stubGlobal('navigator', { clipboard: { writeText } })
  render(<GamePage game={game} />)

  fireEvent.click(screen.getByRole('button', { name: 'Copy link' }))

  expect((await screen.findByRole('status')).textContent).toBe('Copied.')
  expect(writeText).toHaveBeenCalledWith(`${window.location.origin}/join/g-1#join-1`)
})

test('F-01.1 says so when the browser refuses to copy', async () => {
  vi.stubGlobal('navigator', { clipboard: { writeText: vi.fn().mockRejectedValue(new Error('denied')) } })
  render(<GamePage game={game} />)

  fireEvent.click(screen.getByRole('button', { name: 'Copy link' }))

  expect((await screen.findByRole('alert')).textContent).toContain('Copying failed')
  expect(screen.queryByRole('status')).toBeNull()
})

test('F-01.1 says so when the browser has no clipboard', async () => {
  vi.stubGlobal('navigator', {})
  render(<GamePage game={game} />)

  fireEvent.click(screen.getByRole('button', { name: 'Copy link' }))

  expect((await screen.findByRole('alert')).textContent).toContain('Copying failed')
})

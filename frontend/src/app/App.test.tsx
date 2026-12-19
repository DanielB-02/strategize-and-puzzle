import { cleanup, render, screen } from '@testing-library/react'
import { afterEach, expect, test } from 'vitest'
import { App } from './App'

afterEach(() => {
  cleanup()
  window.history.replaceState(null, '', '/')
})

test('shows the home page on /', () => {
  render(<App />)

  expect(screen.getByRole('button', { name: 'Create game' })).toBeTruthy()
})

test('shows the join page on an invite link', () => {
  window.history.replaceState(null, '', '/join/g-1#join-1')

  render(<App />)

  expect(screen.getByRole('status').textContent).toContain('invited')
})

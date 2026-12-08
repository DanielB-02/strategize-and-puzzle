import { cleanup, render, screen } from '@testing-library/react'
import { afterEach, expect, test } from 'vitest'
import { HomePage } from './HomePage'

afterEach(cleanup)

test('shows the game title as the main heading', () => {
  render(<HomePage />)

  expect(screen.getByRole('heading', { level: 1 }).textContent).toBe('Strategize and Puzzle')
})

import { cleanup, render, screen } from '@testing-library/react'
import { afterEach, expect, test } from 'vitest'
import { JoinPage } from './JoinPage'

afterEach(cleanup)

test('tells the invited player that joining is not built yet', () => {
  render(<JoinPage />)

  expect(screen.getByRole('status').textContent).toContain('not built yet')
})

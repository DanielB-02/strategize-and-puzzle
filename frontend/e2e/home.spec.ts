import { expect, test } from '@playwright/test'

// Walking skeleton (phase 0): create a game, get an invite link, see an empty board, and open the link.
test('player 1 creates a game, gets an invite link and an empty board, and the link opens', async ({ page, context }) => {
  // The Content-Security-Policy must not block the app's own files. A blocked file logs a console error that
  // names the policy; other console errors (a missing favicon) are not this test's business.
  const blocked: string[] = []
  page.on('console', (message) => {
    if (message.type() === 'error' && /Content Security Policy|Refused to/i.test(message.text())) {
      blocked.push(message.text())
    }
  })

  const response = await page.goto('/')
  expect(response?.headers()['content-security-policy']).toContain("default-src 'self'")
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Strategize and Puzzle')

  await page.getByRole('button', { name: 'Create game' }).click()

  const invite = page.getByLabel('Invite link')
  await expect(invite).toHaveValue(/\/join\/[0-9a-f-]{36}#[A-Za-z0-9_-]{43}$/)
  const board = page.getByRole('table', { name: 'Board' })
  await expect(board.locator('td[data-square]')).toHaveCount(100)
  await expect(board.locator('td.lake')).toHaveCount(8)

  // The invite link opens the app, not a 404 (review finding 1.2).
  const opponent = await context.newPage()
  const joined = await opponent.goto(await invite.inputValue())
  expect(joined?.status()).toBe(200)
  await expect(opponent.getByRole('status')).toContainText('invited to a game')

  expect(blocked).toEqual([])
})

import { expect, test } from '@playwright/test'

test('the home page shows the game title', async ({ page }) => {
  await page.goto('/')

  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Strategize and Puzzle')
})

// Steiger: Feature-Sliced Design import rules (guardrail 04, I-01). Listed in .github/CODEOWNERS.
// Versions are pinned in package.json because Steiger is still 0.x.
import fsd from '@feature-sliced/steiger-plugin'
import { defineConfig } from 'steiger'

export default defineConfig([...fsd.configs.recommended])

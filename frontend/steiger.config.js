// Steiger: Feature-Sliced Design import rules (guardrail 04, I-01). Protected path.
// Versions are pinned in package.json because Steiger is still 0.x (docs/phase0-proposal.md, item 11).
import fsd from '@feature-sliced/steiger-plugin'
import { defineConfig } from 'steiger'

export default defineConfig([...fsd.configs.recommended])

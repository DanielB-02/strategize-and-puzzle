// ESLint flat config. Protected path (linter config). Run with --max-warnings 0 (guardrail 03).
import js from '@eslint/js'
import { defineConfig, globalIgnores } from 'eslint/config'
import reactHooks from 'eslint-plugin-react-hooks'
import reactRefresh from 'eslint-plugin-react-refresh'
import globals from 'globals'
import tseslint from 'typescript-eslint'

export default defineConfig([
  globalIgnores(['dist', 'test-results', 'playwright-report', 'blob-report']),
  {
    files: ['**/*.{ts,tsx}'],
    extends: [
      js.configs.recommended,
      tseslint.configs.recommended,
      reactHooks.configs.flat.recommended,
      reactRefresh.configs.vite,
    ],
    languageOptions: {
      ecmaVersion: 2023,
      globals: globals.browser,
    },
  },

  // I-01: the frontend contains no game rules, and game types come only from the generated client.
  // Everything outside shared/api imports them through its public API, '@/shared/api', never from the
  // generated files themselves and never from the backend. ESLint's own no-restricted-imports does this
  // without a new dependency (docs/project-plan.md names import/no-restricted-paths from eslint-plugin-import).
  {
    files: ['src/**/*.{ts,tsx}'],
    ignores: ['src/shared/api/**'],
    rules: {
      'no-restricted-imports': ['error', {
        patterns: [
          {
            group: ['**/shared/api/*', '!**/shared/api/index'],
            message: 'Import game types from @/shared/api, its public API (I-01).',
          },
          {
            group: ['**/openapi.json', '**/schema.d', '**/schema.d.ts'],
            message: 'The generated contract is read only by shared/api (I-01).',
          },
          {
            group: ['**/backend/**'],
            message: 'The frontend never imports backend code; game rules live in the engine (I-01).',
          },
        ],
      }],
    },
  },
])

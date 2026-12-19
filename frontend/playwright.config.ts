import { defineConfig, devices } from '@playwright/test'

// CI runs Chromium (--project=chromium). Firefox and WebKit are configured for a later three-browser run; no
// workflow runs them yet.
// Since the walking skeleton (item 57) the tests run against the real server: the jar, with Postgres behind it
// (DATABASE_URL). Build first: npm run build, then ./mvnw -B -DskipTests package -pl backend/server -am.
export default defineConfig({
  testDir: './e2e',
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? 'github' : 'list',
  use: {
    baseURL: 'http://localhost:8080',
    trace: 'on-first-retry',
  },
  projects: [
    { name: 'chromium', use: { ...devices['Desktop Chrome'] } },
    { name: 'firefox', use: { ...devices['Desktop Firefox'] } },
    { name: 'webkit', use: { ...devices['Desktop Safari'] } },
  ],
  webServer: {
    command: 'java -jar ../backend/server/target/server-0.1.0-SNAPSHOT.jar',
    url: 'http://localhost:8080/actuator/health/liveness',
    reuseExistingServer: !process.env.CI,
    timeout: 120_000,
  },
})

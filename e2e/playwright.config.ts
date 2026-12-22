import { defineConfig } from '@playwright/test';

/** Runs against the copy started with "docker compose up". CHROME can name an installed browser, BASE_URL another copy. */
export default defineConfig({
  timeout: 120_000,
  reporter: 'list',
  use: {
    baseURL: process.env.BASE_URL ?? 'http://localhost:3000',
    timezoneId: 'Asia/Kolkata',
    actionTimeout: 10_000,
    screenshot: 'only-on-failure',
    trace: 'retain-on-failure',
    launchOptions: process.env.CHROME ? { executablePath: process.env.CHROME } : {},
  },
});

import { defineConfig } from "@playwright/test";
export default defineConfig({
  testDir: "./tests",
  fullyParallel: true,
  use: {
    baseURL: "http://127.0.0.1:5175",
    headless: true,
    launchOptions: process.env.CHROMIUM_PATH
      ? { executablePath: process.env.CHROMIUM_PATH }
      : {},
  },
  webServer: {
    command: "npm run dev -- --port 5175 --host 127.0.0.1",
    url: "http://127.0.0.1:5175",
    reuseExistingServer: false,
    env: {
      VITE_COGNITO_ISSUER: "https://cognito.test/pool",
      VITE_COGNITO_CLIENT_ID: "test-client",
      VITE_COGNITO_DOMAIN: "https://login.test",
    },
  },
});

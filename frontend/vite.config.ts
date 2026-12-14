import { defineConfig } from "vitest/config";
import react from "@vitejs/plugin-react";

// In development the UI runs on :5173 and forwards API calls to the Spring Boot backend,
// so the browser sees a single origin and no CORS configuration is needed.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      "/api": {
        target: process.env.API_URL ?? "http://localhost:8080",
        changeOrigin: true,
      },
    },
  },
  test: {
    environment: "jsdom",
    setupFiles: ["./src/test/setup.ts"],
    restoreMocks: true,
  },
});

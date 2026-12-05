import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      "/kafka-api": {
        target: "http://localhost:8082",
        rewrite: (p) => p.replace(/^\/kafka-api/, ""),
      },
      "/rabbit-api": {
        target: "http://localhost:8083",
        rewrite: (p) => p.replace(/^\/rabbit-api/, ""),
      },
      "/api": { target: "http://localhost:8081" },
      "/messages": { target: "http://localhost:8081" },
    },
  },
});

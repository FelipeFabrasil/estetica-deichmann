import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  // Required for the slim Docker image (copies .next/standalone).
  output: "standalone",
  // /api is proxied at runtime by src/app/api/[...path]/route.ts (BACKEND_URL).
  // Kept empty so local / Fly / Render resolve BACKEND_URL from the environment.
};

export default nextConfig;
